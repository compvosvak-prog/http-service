package app.domain;

public record CustomerFilter(String nameContains, Boolean hasDriverLicense, Boolean renting, Integer minAge) {
    public static final CustomerFilter NONE = new CustomerFilter(null, null, null, null);
}
