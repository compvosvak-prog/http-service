package app.domain;

import app.repository.CustomerRepository;
import app.repository.VehicleRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

class RentalServiceTest {
    private MutableClock clock;
    private RentalService service;

    @BeforeEach
    void setUp() {
        clock = new MutableClock();
        service = new RentalService(clock, new VehicleRepository(), new CustomerRepository());
    }

    @Test
    void vehicleCrud() {
        VehicleInfo first = service.createVehicle(VehicleType.BIKE, " Stels ");
        VehicleInfo second = service.createVehicle(VehicleType.CAR, "Kia");
        assertEquals(1L, first.id());
        assertEquals(2L, second.id());
        assertEquals("Stels", first.model());
        assertEquals(VehicleStatus.AVAILABLE, first.status());
        assertEquals(first, service.getVehicle(first.id()));
        assertEquals(List.of(first, second), service.listVehicles(VehicleFilter.NONE));
        assertEquals("Forward", service.updateVehicle(first.id(), VehicleType.BIKE, "Forward").model());
        service.deleteVehicle(first.id());
        assertThrows(NotFoundException.class, () -> service.getVehicle(first.id()));
        assertThrows(NotFoundException.class, () -> service.deleteVehicle(first.id()));
        assertEquals(List.of(second), service.listVehicles(VehicleFilter.NONE));
        assertEquals(3L, service.createVehicle(VehicleType.SCOOTER, "Xiaomi").id());
    }

    @Test
    void customerCrud() {
        CustomerInfo first = service.createCustomer(" Анна ", 25, true);
        CustomerInfo second = service.createCustomer("Пётр", 16, false);
        assertEquals(1L, first.id());
        assertEquals(2L, second.id());
        assertEquals("Анна", first.name());
        assertEquals(0L, first.totalSpent());
        assertEquals(first, service.getCustomer(first.id()));
        assertEquals(List.of(first, second), service.listCustomers(CustomerFilter.NONE));
        CustomerInfo updated = service.updateCustomer(second.id(), "Пётр", 18, true);
        assertEquals(18, updated.age());
        assertTrue(updated.hasDriverLicense());
        service.deleteCustomer(first.id());
        assertThrows(NotFoundException.class, () -> service.getCustomer(first.id()));
        assertThrows(NotFoundException.class, () -> service.deleteCustomer(first.id()));
        assertEquals(List.of(updated), service.listCustomers(CustomerFilter.NONE));
        assertEquals(3L, service.createCustomer("Иван", 30, true).id());
    }

    @Test
    void invalidVehicleDataDoesNotCreateOrChangeResource() {
        assertThrows(ValidationException.class, () -> service.createVehicle(null, "Stels"));
        assertThrows(ValidationException.class, () -> service.createVehicle(VehicleType.BIKE, " "));
        assertThrows(ValidationException.class, () -> service.createVehicle(VehicleType.BIKE, "x".repeat(101)));
        assertTrue(service.listVehicles(VehicleFilter.NONE).isEmpty());
        VehicleInfo bike = service.createVehicle(VehicleType.BIKE, "x".repeat(100));
        assertEquals(1L, bike.id());
        assertThrows(ValidationException.class, () -> service.updateVehicle(bike.id(), VehicleType.BIKE, ""));
        assertThrows(RuleViolationException.class, () -> service.updateVehicle(bike.id(), VehicleType.CAR, "Kia"));
        assertEquals(bike, service.getVehicle(bike.id()));
    }

    @Test
    void invalidCustomerDataDoesNotCreateOrChangeResource() {
        assertThrows(ValidationException.class, () -> service.createCustomer("", 25, true));
        assertThrows(ValidationException.class, () -> service.createCustomer("x".repeat(101), 25, true));
        assertThrows(ValidationException.class, () -> service.createCustomer("Анна", 0, true));
        assertThrows(ValidationException.class, () -> service.createCustomer("Анна", 121, true));
        assertTrue(service.listCustomers(CustomerFilter.NONE).isEmpty());
        CustomerInfo customer = service.createCustomer("x".repeat(100), 1, false);
        assertEquals(1L, customer.id());
        CustomerInfo older = service.createCustomer("Иван", 120, true);
        assertEquals(120, older.age());
        assertThrows(ValidationException.class, () -> service.updateCustomer(customer.id(), "Анна", 121, true));
        assertEquals(customer, service.getCustomer(customer.id()));
    }

    @Test
    void missingResources() {
        assertThrows(NotFoundException.class, () -> service.getVehicle(999));
        assertThrows(NotFoundException.class, () -> service.getCustomer(999));
        assertThrows(NotFoundException.class, () -> service.updateVehicle(999, VehicleType.BIKE, "Stels"));
        assertThrows(NotFoundException.class, () -> service.updateCustomer(999, "Анна", 25, true));
        assertThrows(NotFoundException.class, () -> service.vehiclesOf(999));
        assertThrows(NotFoundException.class, () -> service.returnVehicle(999));
        VehicleInfo bike = service.createVehicle(VehicleType.BIKE, "Stels");
        CustomerInfo customer = service.createCustomer("Анна", 25, true);
        assertThrows(NotFoundException.class, () -> service.rent(999, customer.id()));
        assertThrows(NotFoundException.class, () -> service.rent(bike.id(), 999));
        assertEquals(bike, service.getVehicle(bike.id()));
    }

    @ParameterizedTest
    @CsvSource({"BIKE,14", "SCOOTER,16", "CAR,21"})
    void minimumAge(VehicleType type, int minimumAge) {
        VehicleInfo vehicle = service.createVehicle(type, "Model");
        CustomerInfo tooYoung = service.createCustomer("Младший", minimumAge - 1, true);
        CustomerInfo oldEnough = service.createCustomer("Старший", minimumAge, true);
        assertThrows(RuleViolationException.class, () -> service.rent(vehicle.id(), tooYoung.id()));
        assertEquals(vehicle, service.getVehicle(vehicle.id()));
        assertTrue(service.vehiclesOf(tooYoung.id()).isEmpty());
        assertEquals(VehicleStatus.RENTED, service.rent(vehicle.id(), oldEnough.id()).status());
    }

    @Test
    void licenseRequiredOnlyForCar() {
        CustomerInfo customer = service.createCustomer("Анна", 25, false);
        VehicleInfo car = service.createVehicle(VehicleType.CAR, "Kia");
        VehicleInfo bike = service.createVehicle(VehicleType.BIKE, "Stels");
        VehicleInfo scooter = service.createVehicle(VehicleType.SCOOTER, "Xiaomi");
        assertThrows(RuleViolationException.class, () -> service.rent(car.id(), customer.id()));
        assertEquals(car, service.getVehicle(car.id()));
        assertEquals(VehicleStatus.RENTED, service.rent(bike.id(), customer.id()).status());
        assertEquals(VehicleStatus.RENTED, service.rent(scooter.id(), customer.id()).status());
    }

    @Test
    void rentChangesStateAndCannotRentTwice() {
        long customer = service.createCustomer("Анна", 25, true).id();
        long other = service.createCustomer("Иван", 30, true).id();
        long bike = service.createVehicle(VehicleType.BIKE, "Stels").id();
        VehicleInfo rented = service.rent(bike, customer);
        assertEquals(VehicleStatus.RENTED, rented.status());
        assertEquals(Long.valueOf(customer), rented.renterId());
        assertEquals(clock.instant(), rented.rentedAt());
        assertEquals(List.of(rented), service.vehiclesOf(customer));
        assertThrows(ConflictException.class, () -> service.rent(bike, other));
        assertEquals(rented, service.getVehicle(bike));
        assertTrue(service.vehiclesOf(other).isEmpty());
        assertEquals(0L, service.getCustomer(customer).totalSpent());
    }

    @Test
    void cannotRentThirdVehicleButCanAfterReturn() {
        long customer = service.createCustomer("Анна", 25, true).id();
        long first = service.createVehicle(VehicleType.BIKE, "Stels").id();
        long second = service.createVehicle(VehicleType.SCOOTER, "Xiaomi").id();
        long third = service.createVehicle(VehicleType.BIKE, "Forward").id();
        service.rent(first, customer);
        service.rent(second, customer);
        assertThrows(RuleViolationException.class, () -> service.rent(third, customer));
        assertEquals(VehicleStatus.AVAILABLE, service.getVehicle(third).status());
        assertEquals(2, service.vehiclesOf(customer).size());
        service.returnVehicle(first);
        assertEquals(VehicleStatus.RENTED, service.rent(third, customer).status());
        assertEquals(2, service.vehiclesOf(customer).size());
    }

    @Test
    void onlyOneCarAtATime() {
        long customer = service.createCustomer("Анна", 25, true).id();
        long first = service.createVehicle(VehicleType.CAR, "Kia").id();
        long second = service.createVehicle(VehicleType.CAR, "Lada").id();
        service.rent(first, customer);
        assertThrows(RuleViolationException.class, () -> service.rent(second, customer));
        assertEquals(1, service.vehiclesOf(customer).size());
        assertEquals(VehicleStatus.AVAILABLE, service.getVehicle(second).status());
        service.returnVehicle(first);
        assertEquals(VehicleStatus.RENTED, service.rent(second, customer).status());
    }

    @Test
    void cannotDeleteRentedResourcesOrInvalidateRental() {
        CustomerInfo customer = service.createCustomer("Анна", 25, true);
        long car = service.createVehicle(VehicleType.CAR, "Kia").id();
        VehicleInfo rented = service.rent(car, customer.id());
        assertThrows(ConflictException.class, () -> service.deleteVehicle(car));
        assertThrows(ConflictException.class, () -> service.deleteCustomer(customer.id()));
        assertThrows(RuleViolationException.class,
                () -> service.updateCustomer(customer.id(), "Анна", 25, false));
        assertThrows(RuleViolationException.class,
                () -> service.updateCustomer(customer.id(), "Анна", 20, true));
        assertEquals(customer, service.getCustomer(customer.id()));
        assertEquals(rented, service.getVehicle(car));
        assertEquals("Kia Rio", service.updateVehicle(car, VehicleType.CAR, "Kia Rio").model());
        assertEquals("Анна П.", service.updateCustomer(customer.id(), "Анна П.", 30, true).name());
        service.returnVehicle(car);
        assertFalse(service.updateCustomer(customer.id(), "Анна", 20, false).hasDriverLicense());
        service.deleteVehicle(car);
        service.deleteCustomer(customer.id());
        assertTrue(service.listVehicles(VehicleFilter.NONE).isEmpty());
        assertTrue(service.listCustomers(CustomerFilter.NONE).isEmpty());
    }

    @Test
    void returnClearsRentalAndAccumulatesExpenses() {
        long customer = service.createCustomer("Анна", 25, true).id();
        long bike = service.createVehicle(VehicleType.BIKE, "Stels").id();
        long car = service.createVehicle(VehicleType.CAR, "Kia").id();
        assertThrows(ConflictException.class, () -> service.returnVehicle(bike));
        service.rent(bike, customer);
        clock.advance(Duration.ofMinutes(60).plusSeconds(1));
        ReturnReceipt first = service.returnVehicle(bike);
        assertEquals(61L, first.minutes());
        assertEquals(300L, first.cost());
        assertEquals(300L, first.customer().totalSpent());
        assertEquals(VehicleStatus.AVAILABLE, first.vehicle().status());
        assertNull(first.vehicle().renterId());
        assertNull(first.vehicle().rentedAt());
        assertEquals(first.vehicle(), service.getVehicle(bike));
        assertEquals(first.customer(), service.getCustomer(customer));
        assertTrue(service.vehiclesOf(customer).isEmpty());
        assertThrows(ConflictException.class, () -> service.returnVehicle(bike));
        assertEquals(300L, service.getCustomer(customer).totalSpent());
        service.rent(car, customer);
        ReturnReceipt second = service.returnVehicle(car);
        assertEquals(900L, second.cost());
        assertEquals(1200L, second.customer().totalSpent());
        assertEquals(1200L, service.updateCustomer(customer, "Анна", 26, true).totalSpent());
    }

    @ParameterizedTest
    @CsvSource({"BIKE,0,1,150", "BIKE,3540,59,150", "BIKE,3600,60,150", "BIKE,3601,61,300",
                "CAR,3600,60,900", "CAR,3601,61,1500", "SCOOTER,420,7,50", "SCOOTER,421,8,56"})
    void calculatesCostAtBoundaries(VehicleType type, long seconds, long minutes, long cost) {
        long customer = service.createCustomer("Анна", 25, true).id();
        long vehicle = service.createVehicle(type, "Model").id();
        service.rent(vehicle, customer);
        clock.advance(Duration.ofSeconds(seconds));
        ReturnReceipt receipt = service.returnVehicle(vehicle);
        assertEquals(minutes, receipt.minutes());
        assertEquals(cost, receipt.cost());
        assertEquals(cost, receipt.customer().totalSpent());
    }

    @Test
    void vehicleFilters() {
        long customer = service.createCustomer("Анна", 25, true).id();
        VehicleInfo bike = service.createVehicle(VehicleType.BIKE, "Stels Navigator");
        VehicleInfo car = service.createVehicle(VehicleType.CAR, "Kia Rio");
        VehicleInfo rented = service.rent(bike.id(), customer);
        assertEquals(List.of(car), service.listVehicles(new VehicleFilter(VehicleType.CAR, null, null, null)));
        assertEquals(List.of(car), service.listVehicles(new VehicleFilter(null, VehicleStatus.AVAILABLE, null, null)));
        assertEquals(List.of(rented), service.listVehicles(new VehicleFilter(null, VehicleStatus.RENTED, null, null)));
        assertEquals(List.of(rented), service.listVehicles(new VehicleFilter(null, null, "STELS", null)));
        assertEquals(List.of(rented), service.listVehicles(new VehicleFilter(null, null, null, customer)));
        assertEquals(List.of(rented), service.listVehicles(new VehicleFilter(VehicleType.BIKE, VehicleStatus.RENTED, "navigator", customer)));
        assertTrue(service.listVehicles(new VehicleFilter(VehicleType.CAR, VehicleStatus.RENTED, null, null)).isEmpty());
    }

    @Test
    void customerFilters() {
        CustomerInfo anna = service.createCustomer("Анна", 25, true);
        CustomerInfo petr = service.createCustomer("Пётр", 16, false);
        long bike = service.createVehicle(VehicleType.BIKE, "Stels").id();
        service.rent(bike, anna.id());
        assertEquals(List.of(anna), service.listCustomers(new CustomerFilter("АНН", null, null, null)));
        assertEquals(List.of(anna), service.listCustomers(new CustomerFilter(null, true, null, null)));
        assertEquals(List.of(anna), service.listCustomers(new CustomerFilter(null, null, true, null)));
        assertEquals(List.of(petr), service.listCustomers(new CustomerFilter(null, null, false, null)));
        assertEquals(List.of(anna), service.listCustomers(new CustomerFilter(null, null, null, 25)));
        assertEquals(List.of(anna), service.listCustomers(new CustomerFilter("ан", true, true, 21)));
        assertTrue(service.listCustomers(new CustomerFilter(null, false, true, null)).isEmpty());
    }

    @Test
    void rejectsControlCharacters() {
        assertThrows(ValidationException.class, () -> service.createCustomer("\0", 25, true));
        assertThrows(ValidationException.class, () -> service.createVehicle(VehicleType.BIKE, "A\0B"));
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

    private static class MutableClock extends Clock {
        private Instant now = Instant.parse("2026-01-01T00:00:00Z");

        void advance(Duration duration) { now = now.plus(duration); }
        @Override public ZoneId getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(ZoneId zone) { return Clock.fixed(now, zone); }
        @Override public Instant instant() { return now; }
    }
}
