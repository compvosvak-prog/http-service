package app.http;

import app.domain.RentalService;
import app.domain.VehicleFilter;
import app.domain.VehicleStatus;
import app.domain.VehicleType;

public final class VehicleHandlers {

    private final RentalService service;

    public VehicleHandlers(RentalService service) {
        this.service = service;
    }

    public void register(Router router) {
        router.add("GET", "/vehicles", this::list);
        router.add("POST", "/vehicles", this::create);
        router.add("GET", "/vehicles/{id}", this::get);
        router.add("PUT", "/vehicles/{id}", this::update);
        router.add("DELETE", "/vehicles/{id}", this::delete);
        router.add("POST", "/vehicles/{id}/rent", this::rent);
        router.add("POST", "/vehicles/{id}/return", this::giveBack);
    }

    private Response list(Request request) {
        request.allowQuery("type", "status", "q", "renterId");
        String type = request.queryString("type");
        String status = request.queryString("status");
        VehicleFilter filter = new VehicleFilter(
                type == null ? null : VehicleType.parse(type),
                status == null ? null : VehicleStatus.parse(status),
                request.queryString("q"),
                request.queryLong("renterId"));
        return Response.ok(Views.vehicles(service.listVehicles(filter)));
    }

    private Response create(Request request) {
        JsonObject json = request.json();
        json.allowOnly("type", "model");
        var vehicle = service.createVehicle(VehicleType.parse(json.string("type")), json.string("model"));
        return Response.created(Views.vehicle(vehicle), "/vehicles/" + vehicle.id());
    }

    private Response get(Request request) {
        return Response.ok(Views.vehicle(service.getVehicle(request.id(0))));
    }

    private Response update(Request request) {
        long id = request.id(0);
        JsonObject json = request.json();
        json.allowOnly("type", "model");
        var vehicle = service.updateVehicle(id, VehicleType.parse(json.string("type")), json.string("model"));
        return Response.ok(Views.vehicle(vehicle));
    }

    private Response delete(Request request) {
        service.deleteVehicle(request.id(0));
        return Response.noContent();
    }

    private Response rent(Request request) {
        long vehicleId = request.id(0);
        JsonObject json = request.json();
        json.allowOnly("customerId");
        return Response.ok(Views.vehicle(service.rent(vehicleId, json.longValue("customerId"))));
    }

    private Response giveBack(Request request) {
        return Response.ok(Views.receipt(service.returnVehicle(request.id(0))));
    }
}
