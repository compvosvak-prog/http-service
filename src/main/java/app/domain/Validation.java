package app.domain;

final class Validation {
    private static boolean visible(int codePoint) {
        return !Character.isWhitespace(codePoint) && !Character.isSpaceChar(codePoint)
                && Character.getType(codePoint) != Character.FORMAT;
    }

    private static boolean invalid(int codePoint) {
        return Character.isISOControl(codePoint) || Character.getType(codePoint) == Character.SURROGATE;
    }

    private Validation() {
    }

    static String text(String value, String field) {
        if (value == null || value.codePoints().noneMatch(Validation::visible)
                || value.codePoints().anyMatch(Validation::invalid)) {
            throw new ValidationException("Поле '" + field + "' не должно быть пустым или содержать управляющие символы");
        }
        String trimmed = value.strip();
        if (trimmed.length() > 100) {
            throw new ValidationException("Поле '" + field + "' длиннее 100 символов");
        }
        return trimmed;
    }
}
