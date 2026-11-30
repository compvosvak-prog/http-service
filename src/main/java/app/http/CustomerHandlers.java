package app.http;

import app.domain.CustomerFilter;
import app.domain.RentalService;

public final class CustomerHandlers {

    private final RentalService service;

    public CustomerHandlers(RentalService service) {
        this.service = service;
    }

    public void register(Router router) {
        router.add("GET", "/customers", this::list);
        router.add("POST", "/customers", this::create);
        router.add("GET", "/customers/{id}", this::get);
        router.add("PUT", "/customers/{id}", this::update);
        router.add("DELETE", "/customers/{id}", this::delete);
        router.add("GET", "/customers/{id}/vehicles", this::vehicles);
    }

    private Response list(Request request) {
        request.allowQuery("q", "hasLicense", "renting", "minAge");
        CustomerFilter filter = new CustomerFilter(
                request.queryString("q"),
                request.queryBoolean("hasLicense"),
                request.queryBoolean("renting"),
                request.queryInt("minAge"));
        return Response.ok(Views.customers(service.listCustomers(filter)));
    }

    private Response create(Request request) {
        JsonObject json = request.json();
        json.allowOnly("name", "age", "hasDriverLicense");
        var customer = service.createCustomer(json.string("name"), json.integer("age"),
                json.bool("hasDriverLicense", false));
        return Response.created(Views.customer(customer), "/customers/" + customer.id());
    }

    private Response get(Request request) {
        return Response.ok(Views.customer(service.getCustomer(request.id(0))));
    }

    private Response update(Request request) {
        long id = request.id(0);
        JsonObject json = request.json();
        json.allowOnly("name", "age", "hasDriverLicense");
        var customer = service.updateCustomer(id, json.string("name"), json.integer("age"),
                json.bool("hasDriverLicense", false));
        return Response.ok(Views.customer(customer));
    }

    private Response delete(Request request) {
        service.deleteCustomer(request.id(0));
        return Response.noContent();
    }

    private Response vehicles(Request request) {
        return Response.ok(Views.vehicles(service.vehiclesOf(request.id(0))));
    }
}
