package app.domain;

import java.time.Clock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class RentalService {

    public static final int MAX_VEHICLES_PER_CUSTOMER = 2;
    public static final int MAX_CARS_PER_CUSTOMER = 1;

    private final Clock clock;
    private final Map<Long, Vehicle> vehicles = new LinkedHashMap<>();
    private final Map<Long, Customer> customers = new LinkedHashMap<>();
    private long nextVehicleId = 1;
    private long nextCustomerId = 1;

    public RentalService(Clock clock) {
        this.clock = clock;
    }

    // ---------- транспорт ----------

    public synchronized VehicleInfo createVehicle(VehicleType type, String model) {
        Vehicle vehicle = Vehicle.create(type, nextVehicleId, model);
        vehicles.put(vehicle.id(), vehicle);
        nextVehicleId++;
        return VehicleInfo.of(vehicle);
    }

    public synchronized VehicleInfo getVehicle(long id) {
        return VehicleInfo.of(findVehicle(id));
    }

    public synchronized List<VehicleInfo> listVehicles(VehicleFilter filter) {
        List<VehicleInfo> result = new ArrayList<>();
        for (Vehicle v : vehicles.values()) {
            if (filter.type() != null && v.type() != filter.type()) {
                continue;
            }
            if (filter.status() != null && v.isRented() != (filter.status() == VehicleStatus.RENTED)) {
                continue;
            }
            if (filter.renterId() != null && !filter.renterId().equals(v.renterId())) {
                continue;
            }
            if (filter.modelContains() != null && !containsIgnoreCase(v.model(), filter.modelContains())) {
                continue;
            }
            result.add(VehicleInfo.of(v));
        }
        return result;
    }

    /** Полная замена. Тип транспорта менять нельзя: это был бы уже другой объект. */
    public synchronized VehicleInfo updateVehicle(long id, VehicleType type, String model) {
        Vehicle vehicle = findVehicle(id);
        if (type == null) {
            throw new ValidationException("Не указан тип транспорта");
        }
        if (type != vehicle.type()) {
            throw new RuleViolationException("Тип транспорта менять нельзя: сейчас " + vehicle.type());
        }
        vehicle.rename(model);
        return VehicleInfo.of(vehicle);
    }

    public synchronized void deleteVehicle(long id) {
        Vehicle vehicle = findVehicle(id);
        if (vehicle.isRented()) {
            throw new ConflictException("Транспорт #" + id + " сейчас в аренде, удалить нельзя");
        }
        vehicles.remove(id);
    }

    // ---------- клиенты ----------

    public synchronized CustomerInfo createCustomer(String name, int age, boolean hasDriverLicense) {
        Customer customer = new Customer(nextCustomerId, name, age, hasDriverLicense);
        customers.put(customer.id(), customer);
        nextCustomerId++;
        return CustomerInfo.of(customer);
    }

    public synchronized CustomerInfo getCustomer(long id) {
        return CustomerInfo.of(findCustomer(id));
    }

    public synchronized List<CustomerInfo> listCustomers(CustomerFilter filter) {
        List<CustomerInfo> result = new ArrayList<>();
        for (Customer c : customers.values()) {
            if (filter.nameContains() != null && !containsIgnoreCase(c.name(), filter.nameContains())) {
                continue;
            }
            if (filter.hasDriverLicense() != null && c.hasDriverLicense() != filter.hasDriverLicense()) {
                continue;
            }
            if (filter.minAge() != null && c.age() < filter.minAge()) {
                continue;
            }
            if (filter.renting() != null && heldBy(c.id()).isEmpty() == filter.renting()) {
                continue;
            }
            result.add(CustomerInfo.of(c));
        }
        return result;
    }

    /**
     * Полная замена данных клиента. Если у клиента уже есть транспорт,
     * новые данные не должны делать аренду недопустимой (например, забрать права при арендованной машине).
     */
    public synchronized CustomerInfo updateCustomer(long id, String name, int age, boolean hasDriverLicense) {
        Customer customer = findCustomer(id);
        Customer candidate = new Customer(id, name, age, hasDriverLicense); // заодно проверяет данные
        for (Vehicle held : heldBy(id)) {
            try {
                held.checkEligibility(candidate);
            } catch (RuleViolationException e) {
                throw new RuleViolationException("Новые данные клиента несовместимы с арендой транспорта #"
                        + held.id() + ": " + e.getMessage());
            }
        }
        customer.applyFrom(candidate);
        return CustomerInfo.of(customer);
    }

    public synchronized void deleteCustomer(long id) {
        findCustomer(id);
        if (!heldBy(id).isEmpty()) {
            throw new ConflictException("У клиента #" + id + " есть невозвращённый транспорт, удалить нельзя");
        }
        customers.remove(id);
    }

    public synchronized List<VehicleInfo> vehiclesOf(long customerId) {
        findCustomer(customerId);
        List<VehicleInfo> result = new ArrayList<>();
        for (Vehicle v : heldBy(customerId)) {
            result.add(VehicleInfo.of(v));
        }
        return result;
    }

    // ---------- операции проката ----------

    /**
     * Выдать транспорт клиенту. Нельзя, если транспорт уже на руках, клиент не подходит по возрасту
     * или правам, либо у него уже максимум транспорта (всего два, из них не больше одной машины).
     */
    public synchronized VehicleInfo rent(long vehicleId, long customerId) {
        Vehicle vehicle = findVehicle(vehicleId);
        Customer customer = findCustomer(customerId);

        if (vehicle.isRented()) {
            throw new ConflictException("Транспорт #" + vehicleId + " уже арендован");
        }
        vehicle.checkEligibility(customer);

        List<Vehicle> held = heldBy(customerId);
        if (held.size() >= MAX_VEHICLES_PER_CUSTOMER) {
            throw new RuleViolationException("У клиента уже " + held.size()
                    + " ед. транспорта, максимум " + MAX_VEHICLES_PER_CUSTOMER);
        }
        if (vehicle.type() == VehicleType.CAR && held.stream().anyMatch(v -> v.type() == VehicleType.CAR)) {
            throw new RuleViolationException("Можно арендовать не больше "
                    + MAX_CARS_PER_CUSTOMER + " автомобиля одновременно");
        }

        vehicle.markRented(customerId, clock.instant());
        return VehicleInfo.of(vehicle);
    }

    /** Принять транспорт обратно и посчитать стоимость по правилам его типа. */
    public synchronized ReturnReceipt returnVehicle(long vehicleId) {
        Vehicle vehicle = findVehicle(vehicleId);
        if (!vehicle.isRented()) {
            throw new ConflictException("Транспорт #" + vehicleId + " не в аренде, возвращать нечего");
        }
        Customer customer = findCustomer(vehicle.renterId());

        Duration duration = Duration.between(vehicle.rentedAt(), clock.instant());
        long minutes = Vehicle.startedMinutes(duration);
        long cost = vehicle.calculateCost(minutes);

        customer.addSpent(cost);
        vehicle.markReturned();
        return new ReturnReceipt(VehicleInfo.of(vehicle), CustomerInfo.of(customer), minutes, cost);
    }

    // ---------- внутреннее ----------

    private Vehicle findVehicle(long id) {
        Vehicle vehicle = vehicles.get(id);
        if (vehicle == null) {
            throw new NotFoundException("Транспорт #" + id + " не найден");
        }
        return vehicle;
    }

    private Customer findCustomer(long id) {
        Customer customer = customers.get(id);
        if (customer == null) {
            throw new NotFoundException("Клиент #" + id + " не найден");
        }
        return customer;
    }

    private List<Vehicle> heldBy(long customerId) {
        List<Vehicle> result = new ArrayList<>();
        for (Vehicle v : vehicles.values()) {
            if (v.renterId() != null && v.renterId() == customerId) {
                result.add(v);
            }
        }
        return result;
    }

    private static boolean containsIgnoreCase(String text, String part) {
        return text.toLowerCase(Locale.ROOT).contains(part.toLowerCase(Locale.ROOT));
    }
}
