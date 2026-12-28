package app.domain;

import app.repository.VehicleRepository;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

class TestVehicles implements VehicleRepository {
    private final Map<Long, Vehicle> data = new LinkedHashMap<>();
    private long nextId = 1;

    public Vehicle save(Vehicle entity) {
        ReflectionTestUtils.setField(entity, "id", nextId);
        data.put(nextId++, entity);
        return entity;
    }

    public Vehicle findById(long id) {
        return data.get(id);
    }

    public Vehicle lockById(long id) {
        return findById(id);
    }

    public void deleteById(long id) {
        data.remove(id);
    }

    public List<Vehicle> findAll() {
        return List.copyOf(data.values());
    }

    public List<Vehicle> findByRenterIdOrderById(long renterId) {
        return data.values().stream().filter(v -> Long.valueOf(renterId).equals(v.renterId())).toList();
    }
}
