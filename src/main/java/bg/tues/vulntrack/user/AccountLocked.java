package bg.tues.vulntrack.user;

import bg.tues.vulntrack.common.DomainEvent;

/** Too many wrong passwords in a row locked the account. */
public record AccountLocked(Long userId, String email) implements DomainEvent {

    @Override
    public Long actorId() {
        return userId;
    }

    @Override
    public String action() {
        return "ACCOUNT_LOCKED";
    }

    @Override
    public String entityType() {
        return "USER";
    }

    @Override
    public Long entityId() {
        return userId;
    }

    @Override
    public String details() {
        return email;
    }
}
