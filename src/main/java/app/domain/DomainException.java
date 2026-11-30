package app.domain;

public abstract sealed class DomainException extends RuntimeException
        permits ValidationException, NotFoundException, ConflictException, RuleViolationException {

    protected DomainException(String message) {
        super(message);
    }
}
