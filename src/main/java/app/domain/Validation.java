package app.domain;

final class Validation {
    private Validation() {
    }

    static String text(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new ValidationException("Поле '" + field + "' не должно быть пустым");
        }
        String trimmed = value.trim();
        if (trimmed.length() > 100) {
            throw new ValidationException("Поле '" + field + "' длиннее 100 символов");
        }
        return trimmed;
    }
}
