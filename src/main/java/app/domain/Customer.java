package app.domain;

import jakarta.persistence.*;

@Entity
@Access(AccessType.FIELD)
@Table(name = "customers")
public class Customer {

    private long id;

    protected Customer() {
    }

    private String name;
    private int age;
    private boolean hasDriverLicense;
    private long totalSpent;

    Customer(long id, String name, int age, boolean hasDriverLicense) {
        this.id = id;
        this.name = Validation.text(name, "name");
        if (age < 1 || age > 120) {
            throw new ValidationException("Возраст должен быть от 1 до 120");
        }
        this.age = age;
        this.hasDriverLicense = hasDriverLicense;
    }

    @Id
    @Access(AccessType.PROPERTY)
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public long getId() {
        return id;
    }

    protected void setId(long id) {
        this.id = id;
    }

    String name() {
        return name;
    }

    int age() {
        return age;
    }

    boolean hasDriverLicense() {
        return hasDriverLicense;
    }

    long totalSpent() {
        return totalSpent;
    }

    void applyFrom(Customer other) {
        this.name = other.name;
        this.age = other.age;
        this.hasDriverLicense = other.hasDriverLicense;
    }

    void addSpent(long amount) {
        this.totalSpent += amount;
    }
}
