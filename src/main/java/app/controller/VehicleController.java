package app.controller;

import app.domain.*;
import tools.jackson.databind.JsonNode;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.net.URI;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping(value = "/vehicles", produces = "application/json")
public class VehicleController {
    private final RentalService service;

    public VehicleController(RentalService service) {
        this.service = service;
    }

    @GetMapping({"", "/"})
    public List<VehicleInfo> list(HttpServletRequest request) {
        QueryParams query = new QueryParams(request.getQueryString());
        query.allowQuery("type", "status", "q", "renterId");
        String type = query.queryString("type");
        String status = query.queryString("status");
        return service.listVehicles(new VehicleFilter(
                type == null ? null : VehicleType.parse(type),
                status == null ? null : VehicleStatus.parse(status),
                query.queryString("q"), query.queryLong("renterId")));
    }

    @PostMapping({"", "/"})
    public ResponseEntity<VehicleInfo> create(@RequestBody Map<String, Object> body) {
        BodyFields json = vehicleFields(body);
        VehicleInfo vehicle = service.createVehicle(VehicleType.parse(json.string("type")), json.string("model"));
        return ResponseEntity.created(URI.create("/vehicles/" + vehicle.id())).body(vehicle);
    }

    @GetMapping({"/{id}", "/{id}/"})
    public VehicleInfo get(@PathVariable("id") String id) {
        return service.getVehicle(QueryParams.id(id));
    }

    @PutMapping({"/{id}", "/{id}/"})
    public VehicleInfo update(@PathVariable("id") String id, @RequestBody Map<String, Object> body) {
        BodyFields json = vehicleFields(body);
        return service.updateVehicle(QueryParams.id(id), VehicleType.parse(json.string("type")), json.string("model"));
    }

    @DeleteMapping({"/{id}", "/{id}/"})
    public ResponseEntity<Void> delete(@PathVariable("id") String id) {
        service.deleteVehicle(QueryParams.id(id));
        return ResponseEntity.noContent().build();
    }

    @PostMapping({"/{id}/rent", "/{id}/rent/"})
    public VehicleInfo rent(@PathVariable("id") String id, @RequestBody Map<String, Object> body) {
        BodyFields json = new BodyFields(body);
        json.allowOnly("customerId");
        return service.rent(QueryParams.id(id), json.longValue("customerId"));
    }

    @PostMapping({"/{id}/return", "/{id}/return/"})
    public ReturnReceipt giveBack(@PathVariable("id") String id,
                                  @RequestBody(required = false) JsonNode body) {
        if (body != null && (!body.isObject() || !body.isEmpty())) {
            throw ApiException.badRequest("Для возврата оставьте тело пустым или передайте {}");
        }
        return service.returnVehicle(QueryParams.id(id));
    }

    private BodyFields vehicleFields(Map<String, Object> body) {
        BodyFields json = new BodyFields(body);
        json.allowOnly("type", "model");
        return json;
    }
}
