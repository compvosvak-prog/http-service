package app.domain;

public final class ConflictException extends DomainException {
    public ConflictException(String message) {
        super(message);
    }
}
