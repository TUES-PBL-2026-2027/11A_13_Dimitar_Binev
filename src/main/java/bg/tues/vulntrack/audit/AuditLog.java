package bg.tues.vulntrack.audit;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import java.time.Instant;
import org.hibernate.annotations.Immutable;

/**
 * One record of who did what and when. Records are only added: the class has no setters, and the
 * database user of the application may not change or delete them.
 */
@Entity
@Immutable
public class AuditLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Only the id, so that the audit does not depend on the users. */
    private Long actorId;

    @Column(nullable = false, length = 50)
    private String action;

    @Column(length = 30)
    private String entityType;

    private Long entityId;

    private String details;

    @Column(nullable = false)
    private Instant occurredAt;

    /** For Hibernate only. */
    protected AuditLog() {
    }

    public AuditLog(
            Long actorId, String action, String entityType, Long entityId, String details, Instant occurredAt) {
        this.actorId = actorId;
        this.action = action;
        this.entityType = entityType;
        this.entityId = entityId;
        this.details = details;
        this.occurredAt = occurredAt;
    }

    public Long getId() {
        return id;
    }

    public Long getActorId() {
        return actorId;
    }

    public String getAction() {
        return action;
    }

    public String getEntityType() {
        return entityType;
    }

    public Long getEntityId() {
        return entityId;
    }

    public String getDetails() {
        return details;
    }

    public Instant getOccurredAt() {
        return occurredAt;
    }
}
