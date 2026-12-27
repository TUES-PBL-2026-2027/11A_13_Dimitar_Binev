package bg.tues.vulntrack.common;

/** A user, an asset or a vulnerability was created, updated or deleted. */
public record EntityChanged(Long actorId, String action, String entityType, Long entityId, String details)
        implements DomainEvent {
}
