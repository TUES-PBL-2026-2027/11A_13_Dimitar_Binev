package bg.tues.vulntrack.common;

/** Something that happened in the system. Every event is written to the audit log. */
public interface DomainEvent {

    /** The user who caused the event, or null for a failed login with an unknown email. */
    Long actorId();

    String action();

    /** The type of the affected object, or null together with {@link #entityId()}. */
    String entityType();

    Long entityId();

    /** A description for people, or null. */
    String details();
}
