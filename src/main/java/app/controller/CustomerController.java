package app.controller;

import app.domain.*;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.net.URI;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping(value = "/customers", produces = "application/json")
public class CustomerController {
    private final RentalService service;

    public CustomerController(RentalService service) {
        this.service = service;
    }

    @GetMapping({"", "/"})
    public List<CustomerInfo> list(HttpServletRequest request) {
        QueryParams query = new QueryParams(request.getQueryString());
        query.allowQuery("q", "hasLicense", "renting", "minAge");
        return service.listCustomers(new CustomerFilter(query.queryString("q"),
                query.queryBoolean("hasLicense"), query.queryBoolean("renting"), query.queryInt("minAge")));
    }

    @PostMapping({"", "/"})
    public ResponseEntity<CustomerInfo> create(@RequestBody Map<String, Object> body) {
        BodyFields json = customerFields(body);
        CustomerInfo customer = service.createCustomer(json.string("name"), json.integer("age"),
                json.bool("hasDriverLicense", false));
        return ResponseEntity.created(URI.create("/customers/" + customer.id())).body(customer);
    }

    @GetMapping({"/{id}", "/{id}/"})
    public CustomerInfo get(@PathVariable("id") String id) {
        return service.getCustomer(QueryParams.id(id));
    }

    @PutMapping({"/{id}", "/{id}/"})
    public CustomerInfo update(@PathVariable("id") String id, @RequestBody Map<String, Object> body) {
        BodyFields json = customerFields(body);
        return service.updateCustomer(QueryParams.id(id), json.string("name"), json.integer("age"),
                json.bool("hasDriverLicense", false));
    }

    @DeleteMapping({"/{id}", "/{id}/"})
    public ResponseEntity<Void> delete(@PathVariable("id") String id) {
        service.deleteCustomer(QueryParams.id(id));
        return ResponseEntity.noContent().build();
    }

    @GetMapping({"/{id}/vehicles", "/{id}/vehicles/"})
    public List<VehicleInfo> vehicles(@PathVariable("id") String id) {
        return service.vehiclesOf(QueryParams.id(id));
    }

    private BodyFields customerFields(Map<String, Object> body) {
        BodyFields json = new BodyFields(body);
        json.allowOnly("name", "age", "hasDriverLicense");
        return json;
    }
}
