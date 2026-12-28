package app.domain;

public final class RuleViolationException extends DomainException {
    public RuleViolationException(String message) {
        super(message);
    }
}
