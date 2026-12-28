package app.domain;

public record VehicleFilter(VehicleType type, VehicleStatus status, String modelContains, Long renterId) {
    public static final VehicleFilter NONE = new VehicleFilter(null, null, null, null);
}
