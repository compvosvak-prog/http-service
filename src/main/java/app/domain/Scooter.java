package app.domain;

@jakarta.persistence.Entity
@jakarta.persistence.DiscriminatorValue("SCOOTER")
public class Scooter extends Vehicle {
    protected Scooter() {
    }

    Scooter(long id, String model) {
        super(id, model);
    }

    @Override
    VehicleType type() {
        return VehicleType.SCOOTER;
    }

    @Override
    int minAge() {
        return 16;
    }

    @Override
    boolean requiresLicense() {
        return false;
    }

    @Override
    long calculateCost(long startedMinutes) {
        return Math.max(50, startedMinutes * 7);
    }
}
