package app.domain;

final class Validation {
    private Validation() {
    }

    static String text(String value, String field) {
        if (value == null || value.isBlank() || value.chars().anyMatch(Character::isISOControl)) {
            throw new ValidationException("Поле '" + field + "' не должно быть пустым или содержать управляющие символы");
        }
        String trimmed = value.strip();
        if (trimmed.length() > 100) {
            throw new ValidationException("Поле '" + field + "' длиннее 100 символов");
        }
        return trimmed;
    }
}
