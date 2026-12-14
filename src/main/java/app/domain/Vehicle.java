package app.domain;

import java.time.Duration;
import java.time.Instant;

public abstract class Vehicle {

    private final long id;
    private String model;
    private Long renterId;
    private Instant rentedAt;

    protected Vehicle(long id, String model) {
        this.id = id;
        this.model = Validation.text(model, "model");
    }

    static Vehicle create(VehicleType type, long id, String model) {
        if (type == null) {
            throw new ValidationException("Не указан тип транспорта");
        }
        return switch (type) {
            case BIKE -> new Bike(id, model);
            case SCOOTER -> new Scooter(id, model);
            case CAR -> new Car(id, model);
        };
    }

    abstract VehicleType type();

    abstract int minAge();

    abstract boolean requiresLicense();

    abstract long calculateCost(long startedMinutes);

    void checkEligibility(Customer customer) {
        if (customer.age() < minAge()) {
            throw new RuleViolationException("Для транспорта типа " + type() + " нужен возраст от "
                    + minAge() + " лет, а клиенту " + customer.age());
        }
        if (requiresLicense() && !customer.hasDriverLicense()) {
            throw new RuleViolationException("Для транспорта типа " + type() + " нужны водительские права");
        }
    }

    static long startedMinutes(Duration duration) {
        if (duration.isNegative() || duration.isZero()) {
            return 1;
        }
        long minutes = duration.toMinutes();
        return Math.max(1, minutes + (duration.minusMinutes(minutes).isZero() ? 0 : 1));
    }

    static long startedHours(long minutes) {
        return (minutes + 59) / 60;
    }

    long id() {
        return id;
    }

    String model() {
        return model;
    }

    void rename(String newModel) {
        this.model = Validation.text(newModel, "model");
    }

    boolean isRented() {
        return renterId != null;
    }

    Long renterId() {
        return renterId;
    }

    Instant rentedAt() {
        return rentedAt;
    }

    void markRented(long customerId, Instant at) {
        this.renterId = customerId;
        this.rentedAt = at;
    }

    void markReturned() {
        this.renterId = null;
        this.rentedAt = null;
    }
}
