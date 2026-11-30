package app.domain;


final class Car extends Vehicle {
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
        long hours = (startedMinutes + 59) / 60;
        return 300 + hours * 600;
    }
}
