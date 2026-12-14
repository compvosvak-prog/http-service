package app.repository;

import app.domain.Vehicle;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.List;
import java.util.function.LongFunction;

public class VehicleRepository {
    private final Map<Long, Vehicle> data = new LinkedHashMap<>();
    private long nextId = 1;

    public Vehicle create(LongFunction<Vehicle> factory) {
        Vehicle value = factory.apply(nextId);
        data.put(nextId++, value);
        return value;
    }

    public Vehicle find(long id) {
        return data.get(id);
    }

    public Collection<Vehicle> findAll() {
        return List.copyOf(data.values());
    }

    public void delete(long id) {
        data.remove(id);
    }
}
