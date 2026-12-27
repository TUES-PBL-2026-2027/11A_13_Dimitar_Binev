package bg.tues.vulntrack.audit;

import bg.tues.vulntrack.common.DomainEvent;
import java.time.Clock;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * Observer: writes every event to the audit log. The services that publish events do not know about it.
 * It runs in the transaction of the change, so there is no change without a record and no record without a change.
 */
@Component
public class AuditLogListener {

    private final AuditLogRepository auditLogRepository;
    private final Clock clock;

    public AuditLogListener(AuditLogRepository auditLogRepository, Clock clock) {
        this.auditLogRepository = auditLogRepository;
        this.clock = clock;
    }

    @EventListener
    public void on(DomainEvent event) {
        auditLogRepository.save(new AuditLog(
                event.actorId(), event.action(), event.entityType(), event.entityId(), event.details(),
                clock.instant()));
    }
}
