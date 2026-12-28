package app.domain;


@jakarta.persistence.Entity
@jakarta.persistence.DiscriminatorValue("CAR")
public class Car extends Vehicle {
    protected Car() {
    }

    Car(long id, String model) {
        super(id, model);
    }

    @Override
    VehicleType type() {
        return VehicleType.CAR;
    }

    @Override
    int minAge() {
        return 21;
    }

    @Override
    boolean requiresLicense() {
        return true;
    }

    @Override
    long calculateCost(long startedMinutes) {
        long hours = startedHours(startedMinutes);
        return 300 + hours * 600;
    }
}
