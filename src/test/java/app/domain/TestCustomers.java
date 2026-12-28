package app.domain;

import app.repository.CustomerRepository;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

class TestCustomers implements CustomerRepository {
    private final Map<Long, Customer> data = new LinkedHashMap<>();
    private long nextId = 1;

    private final TestVehicles vehicles;

    TestCustomers(TestVehicles vehicles) {
        this.vehicles = vehicles;
    }

    public Customer save(Customer entity) {
        ReflectionTestUtils.setField(entity, "id", nextId);
        data.put(nextId++, entity);
        return entity;
    }

    public Customer findById(long id) {
        return data.get(id);
    }

    public Customer lockById(long id) {
        return findById(id);
    }

    public void deleteById(long id) {
        data.remove(id);
    }

    public List<Customer> findByRenting(Boolean renting) {
        if (renting == null) {
            return List.copyOf(data.values());
        }
        var renters = vehicles.findAll().stream().filter(Vehicle::isRented)
                .map(Vehicle::renterId).collect(java.util.stream.Collectors.toSet());
        return data.values().stream().filter(c -> renters.contains(c.getId()) == renting).toList();
    }
}
