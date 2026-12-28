package app;

import app.domain.CustomerFilter;
import app.domain.RentalService;
import app.domain.VehicleType;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.web.client.RestClient;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "spring.datasource.url=${TEST_DB_URL}")
@org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable(named = "TEST_DB_URL", matches = ".+")
class HttpValidationTest {
    @Autowired RentalService service;
    @LocalServerPort int port;

    private int post(String path, String body, String type, String accept) {
        return RestClient.create("http://127.0.0.1:" + port).post().uri(path)
                .header("Content-Type", type).header("Accept", accept).body(body)
                .exchange((request, response) -> response.getStatusCode().value());
    }

    @Test
    void rejectedRequestsDoNotCreateCustomers() {
        String name = UUID.randomUUID().toString();
        String body = "{\"name\":\"" + name + "\",\"age\":25}";
        assertEquals(415, post("/customers", body, "text/plain", "*/*"));
        assertEquals(406, post("/customers", body, "application/json", "application/xml"));
        assertEquals(406, post("/customers", body, "application/json", "application/json;q=0, */*"));
        assertEquals(400, post("/customers", body.replace("\"age\":", "\"age\":23,\"age\":"),
                "application/json", "*/*"));
        for (String invalid : new String[]{"\\u0000", "\\u00a0", "\\u200b", "\\ud800"}) {
            assertEquals(400, post("/customers", body.replace(name, invalid), "application/json", "*/*"));
        }
        assertTrue(service.listCustomers(new CustomerFilter(name, null, null, null)).isEmpty());
    }

    @Test
    void invalidReturnKeepsRentalAndBalance() {
        long customer = service.createCustomer("Anna", 25, true).id();
        long bike = service.createVehicle(VehicleType.BIKE, "Bike").id();
        service.rent(bike, customer);
        String path = "/vehicles/" + bike + "/return";
        for (String invalid : new String[]{"{", "null", "[]", "{} {}", "{\"extra\":1}"}) {
            assertEquals(400, post(path, invalid, "application/json", "*/*"));
            assertEquals(customer, service.getVehicle(bike).renterId());
            assertEquals(0, service.getCustomer(customer).totalSpent());
        }
        assertEquals(200, post(path, "{}", "application/json", "*/*"));
        assertEquals(150, service.getCustomer(customer).totalSpent());
    }
}
