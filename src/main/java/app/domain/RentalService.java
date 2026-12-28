package app.domain;

import app.repository.CustomerRepository;
import app.repository.VehicleRepository;

import java.time.Clock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Set;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;
import java.util.Locale;

@Transactional
public class RentalService {

    private static final int MAX_VEHICLES_PER_CUSTOMER = 2;
    private static final int MAX_CARS_PER_CUSTOMER = 1;

    private final Clock clock;
    private final VehicleRepository vehicles;
    private final CustomerRepository customers;

    public RentalService(Clock clock, VehicleRepository vehicles, CustomerRepository customers) {
        this.clock = clock;
        this.vehicles = vehicles;
        this.customers = customers;
    }

    // ---------- транспорт ----------

    public VehicleInfo createVehicle(VehicleType type, String model) {
        Vehicle vehicle = vehicles.save(Vehicle.create(type, 0, model));
        return VehicleInfo.of(vehicle);
    }

    public VehicleInfo getVehicle(long id) {
        return VehicleInfo.of(requireVehicle(vehicles.findById(id), id));
    }

    public List<VehicleInfo> listVehicles(VehicleFilter filter) {
        List<VehicleInfo> result = new ArrayList<>();
        for (Vehicle v : vehicles.findAll()) {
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
    public VehicleInfo updateVehicle(long id, VehicleType type, String model) {
        Vehicle vehicle = lockVehicle(id);
        if (type == null) {
            throw new ValidationException("Не указан тип транспорта");
        }
        if (type != vehicle.type()) {
            throw new RuleViolationException("Тип транспорта менять нельзя: сейчас " + vehicle.type());
        }
        vehicle.rename(model);
        return VehicleInfo.of(vehicle);
    }

    public void deleteVehicle(long id) {
        Vehicle vehicle = lockVehicle(id);
        if (vehicle.isRented()) {
            throw new ConflictException("Транспорт #" + id + " сейчас в аренде, удалить нельзя");
        }
        vehicles.deleteById(id);
    }

    // ---------- клиенты ----------

    public CustomerInfo createCustomer(String name, int age, boolean hasDriverLicense) {
        Customer customer = customers.save(new Customer(0, name, age, hasDriverLicense));
        return CustomerInfo.of(customer);
    }

    public CustomerInfo getCustomer(long id) {
        return CustomerInfo.of(requireCustomer(customers.findById(id), id));
    }

    public List<CustomerInfo> listCustomers(CustomerFilter filter) {
        List<CustomerInfo> result = new ArrayList<>();
        Set<Long> renters = filter.renting() == null ? Set.of() : customers.renterIds();
        for (Customer c : customers.findAll()) {
            if (filter.nameContains() != null && !containsIgnoreCase(c.name(), filter.nameContains())) {
                continue;
            }
            if (filter.hasDriverLicense() != null && c.hasDriverLicense() != filter.hasDriverLicense()) {
                continue;
            }
            if (filter.minAge() != null && c.age() < filter.minAge()) {
                continue;
            }
            if (filter.renting() != null && renters.contains(c.getId()) != filter.renting()) {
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
    public CustomerInfo updateCustomer(long id, String name, int age, boolean hasDriverLicense) {
        Customer customer = lockCustomer(id);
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

    public void deleteCustomer(long id) {
        lockCustomer(id);
        if (!heldBy(id).isEmpty()) {
            throw new ConflictException("У клиента #" + id + " есть невозвращённый транспорт, удалить нельзя");
        }
        customers.deleteById(id);
    }

    public List<VehicleInfo> vehiclesOf(long customerId) {
        requireCustomer(customers.findById(customerId), customerId);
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
    public VehicleInfo rent(long vehicleId, long customerId) {
        Vehicle vehicle = lockVehicle(vehicleId);
        Customer customer = lockCustomer(customerId);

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

        vehicle.markRented(customer, clock.instant());
        return VehicleInfo.of(vehicle);
    }

    /** Принять транспорт обратно и посчитать стоимость по правилам его типа. */
    public ReturnReceipt returnVehicle(long vehicleId) {
        Vehicle vehicle = lockVehicle(vehicleId);
        if (!vehicle.isRented()) {
            throw new ConflictException("Транспорт #" + vehicleId + " не в аренде, возвращать нечего");
        }
        Customer customer = lockCustomer(vehicle.renter().getId());

        Duration duration = Duration.between(vehicle.rentedAt(), clock.instant());
        long minutes = Vehicle.startedMinutes(duration);
        long cost = vehicle.calculateCost(minutes);

        customer.addSpent(cost);
        vehicle.markReturned();
        return new ReturnReceipt(VehicleInfo.of(vehicle), CustomerInfo.of(customer), minutes, cost);
    }

    // ---------- внутреннее ----------

    private Vehicle lockVehicle(long id) {
        return requireVehicle(vehicles.lockById(id), id);
    }

    private Vehicle requireVehicle(Vehicle vehicle, long id) {
        if (vehicle == null) {
            throw new NotFoundException("Транспорт #" + id + " не найден");
        }
        return vehicle;
    }

    private Customer lockCustomer(long id) {
        return requireCustomer(customers.lockById(id), id);
    }

    private Customer requireCustomer(Customer customer, long id) {
        if (customer == null) {
            throw new NotFoundException("Клиент #" + id + " не найден");
        }
        return customer;
    }

    private List<Vehicle> heldBy(long customerId) {
        return vehicles.findByRenterIdOrderById(customerId);
    }

    private static boolean containsIgnoreCase(String text, String part) {
        return text.toLowerCase(Locale.ROOT).contains(part.toLowerCase(Locale.ROOT));
    }
}
