package app.domain;

final class Bike extends Vehicle {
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
        long hours = (startedMinutes + 59) / 60;
        return hours * 150;
    }
}
