package app.domain;

import jakarta.persistence.EntityManagerFactory;
import org.flywaydb.core.Flyway;
import javax.sql.DataSource;
import java.util.UUID;
import org.hibernate.SessionFactory;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(properties = {
        "spring.datasource.url=${TEST_DB_URL}",
        "spring.jpa.properties.hibernate.generate_statistics=true",
        "logging.level.org.hibernate.stat=OFF"
})
@EnabledIfEnvironmentVariable(named = "TEST_DB_URL", matches = ".+")
class RentalDatabaseTest {
    @Autowired RentalService service;
    @Autowired EntityManagerFactory factory;
    @Autowired JdbcTemplate jdbc;

    @Test
    void upgradeKeepsExistingRows(@Autowired DataSource dataSource) {
        String schema = "upgrade_" + UUID.randomUUID().toString().replace("-", "");
        try {
            Flyway.configure().dataSource(dataSource).schemas(schema).target("1").load().migrate();
            jdbc.update("INSERT INTO " + schema + ".customers(name, age, has_driver_license) VALUES ('Anna', 25, true)");
            jdbc.update("INSERT INTO " + schema + ".vehicles(type, model) VALUES ('BIKE', 'Stels')");

            Flyway.configure().dataSource(dataSource).schemas(schema).load().migrate();
            assertEquals("Anna", jdbc.queryForObject("SELECT name FROM " + schema + ".customers", String.class));
            assertEquals("Stels", jdbc.queryForObject("SELECT model FROM " + schema
                    + ".vehicles WHERE renter_id IS NULL AND rented_at IS NULL", String.class));
        } finally {
            jdbc.execute("DROP SCHEMA IF EXISTS " + schema + " CASCADE");
        }
    }

    @Test
    void listsFortyRentersWithOneQuery() {
        String prefix = UUID.randomUUID().toString();
        for (int i = 0; i < 40; i++) {
            long customer = service.createCustomer("Customer " + i, 30, true).id();
            long bike = service.createVehicle(VehicleType.BIKE, prefix + i).id();
            service.rent(bike, customer);
        }
        var stats = factory.unwrap(SessionFactory.class).getStatistics();
        stats.clear();
        var list = service.listVehicles(new VehicleFilter(null, null, prefix, null));
        assertEquals(40, list.size());
        for (int i = 0; i < 40; i++) {
            assertEquals("Customer " + i, list.get(i).renter().name());
        }
        assertEquals(1, stats.getPrepareStatementCount());

        stats.clear();
        var renters = service.listCustomers(new CustomerFilter(null, null, true, null));
        assertTrue(renters.containsAll(list.stream().map(VehicleInfo::renter).toList()));
        assertEquals(1, stats.getPrepareStatementCount());
    }

    @Test
    void failedReturnRollsBackBothUpdates() {
        long customer = service.createCustomer("Test", 25, true).id();
        long bike = service.createVehicle(VehicleType.BIKE, "Bike").id();
        service.rent(bike, customer);
        assertThrows(ConflictException.class, () -> service.deleteCustomer(customer));
        jdbc.execute("ALTER TABLE customers ADD CONSTRAINT reject_payment CHECK (id <> "
                + customer + " OR total_spent = 0)");
        try {
            assertThrows(org.springframework.dao.DataIntegrityViolationException.class,
                    () -> service.returnVehicle(bike));
            assertEquals(customer, service.getVehicle(bike).renterId());
            assertEquals(0, service.getCustomer(customer).totalSpent());
        } finally {
            jdbc.execute("ALTER TABLE customers DROP CONSTRAINT reject_payment");
        }
        service.returnVehicle(bike);
        assertNull(service.getVehicle(bike).renter());
        assertEquals(150, service.getCustomer(customer).totalSpent());
    }

    @Test
    void simultaneousRentalHasExactlyOneWinner() throws Exception {
        long bike = service.createVehicle(VehicleType.BIKE, "Stels").id();
        long first = service.createCustomer("Анна", 25, true).id();
        long second = service.createCustomer("Иван", 25, true).id();
        CountDownLatch start = new CountDownLatch(1);
        var executor = Executors.newFixedThreadPool(2);
        try {
            var a = executor.submit(() -> tryRent(start, bike, first));
            var b = executor.submit(() -> tryRent(start, bike, second));
            start.countDown();
            boolean firstWon = a.get(5, TimeUnit.SECONDS);
            boolean secondWon = b.get(5, TimeUnit.SECONDS);
            assertNotEquals(firstWon, secondWon);
            assertEquals(Long.valueOf(firstWon ? first : second), service.getVehicle(bike).renterId());
            assertEquals(1, service.vehiclesOf(first).size() + service.vehiclesOf(second).size());
        } finally {
            executor.shutdownNow();
        }
    }

    private boolean tryRent(CountDownLatch start, long bike, long customer) throws InterruptedException {
        start.await();
        try {
            service.rent(bike, customer);
            return true;
        } catch (ConflictException e) {
            return false;
        }
    }

}
