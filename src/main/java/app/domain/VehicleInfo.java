package app.domain;

import java.time.Instant;

public record VehicleInfo(long id, VehicleType type, String model, VehicleStatus status,
                          Long renterId, Instant rentedAt, int minAge, boolean requiresLicense, CustomerInfo renter) {

    static VehicleInfo of(Vehicle v) {
        return new VehicleInfo(v.id(), v.type(), v.model(),
                v.isRented() ? VehicleStatus.RENTED : VehicleStatus.AVAILABLE,
                v.renterId(), v.rentedAt(), v.minAge(), v.requiresLicense(),
                v.isRented() ? CustomerInfo.of(v.renter()) : null);
    }
}
