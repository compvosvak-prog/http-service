package app.domain;

public final class ValidationException extends DomainException {
    public ValidationException(String message) {
        super(message);
    }
}
