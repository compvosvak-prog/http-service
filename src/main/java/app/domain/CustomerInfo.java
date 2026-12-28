package app.domain;

public record CustomerInfo(long id, String name, int age, boolean hasDriverLicense, long totalSpent) {

    static CustomerInfo of(Customer c) {
        return new CustomerInfo(c.getId(), c.name(), c.age(), c.hasDriverLicense(), c.totalSpent());
    }
}
