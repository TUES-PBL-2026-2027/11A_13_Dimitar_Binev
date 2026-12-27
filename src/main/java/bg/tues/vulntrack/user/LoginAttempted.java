package bg.tues.vulntrack.user;

import bg.tues.vulntrack.common.DomainEvent;

/** Someone tried to log in. A refused attempt keeps the email that was entered. */
public record LoginAttempted(Long actorId, boolean successful, String email) implements DomainEvent {

    @Override
    public String action() {
        return successful ? "LOGIN_SUCCEEDED" : "LOGIN_FAILED";
    }

    @Override
    public String entityType() {
        return null;
    }

    @Override
    public Long entityId() {
        return null;
    }

    @Override
    public String details() {
        return successful ? null : email;
    }
}
