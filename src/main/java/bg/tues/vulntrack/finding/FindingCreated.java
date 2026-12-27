package bg.tues.vulntrack.finding;

import bg.tues.vulntrack.common.DomainEvent;

/** A vulnerability was found on an asset. */
public record FindingCreated(Long actorId, Long findingId, String details) implements DomainEvent {

    @Override
    public String action() {
        return "CREATE";
    }

    @Override
    public String entityType() {
        return "FINDING";
    }

    @Override
    public Long entityId() {
        return findingId;
    }
}
