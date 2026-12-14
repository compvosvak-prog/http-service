package app.repository;

import app.domain.Customer;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.List;
import java.util.function.LongFunction;

public class CustomerRepository {
    private final Map<Long, Customer> data = new LinkedHashMap<>();
    private long nextId = 1;

    public Customer create(LongFunction<Customer> factory) {
        Customer value = factory.apply(nextId);
        data.put(nextId++, value);
        return value;
    }

    public Customer find(long id) {
        return data.get(id);
    }

    public Collection<Customer> findAll() {
        return List.copyOf(data.values());
    }

    public void delete(long id) {
        data.remove(id);
    }
}
