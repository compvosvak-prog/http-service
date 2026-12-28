package app.domain;

@jakarta.persistence.Entity
@jakarta.persistence.DiscriminatorValue("BIKE")
public class Bike extends Vehicle {
    protected Bike() {
    }

    Bike(long id, String model) {
        super(id, model);
    }

    @Override
    VehicleType type() {
        return VehicleType.BIKE;
    }

    @Override
    int minAge() {
        return 14;
    }

    @Override
    boolean requiresLicense() {
        return false;
    }

    @Override
    long calculateCost(long startedMinutes) {
        long hours = startedHours(startedMinutes);
        return hours * 150;
    }
}
