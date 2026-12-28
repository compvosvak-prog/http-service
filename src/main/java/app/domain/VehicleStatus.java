package app.domain;

import java.util.Locale;

public enum VehicleStatus {
    AVAILABLE, RENTED;

    public static VehicleStatus parse(String text) {
        try {
            return valueOf(Validation.text(text, "status").toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new ValidationException("Неизвестный статус '" + text + "', допустимы: AVAILABLE, RENTED");
        }
    }
}
