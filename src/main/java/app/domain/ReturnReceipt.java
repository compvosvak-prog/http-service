package app.domain;

public record ReturnReceipt(VehicleInfo vehicle, CustomerInfo customer, long minutes, long cost) {
}
