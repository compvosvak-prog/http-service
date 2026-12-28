package app.domain;

import java.util.Locale;

public enum VehicleType {
    BIKE, SCOOTER, CAR;

    public static VehicleType parse(String text) {
        try {
            return valueOf(Validation.text(text, "type").toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new ValidationException("Неизвестный тип транспорта '" + text + "', допустимы: BIKE, SCOOTER, CAR");
        }
    }
}
