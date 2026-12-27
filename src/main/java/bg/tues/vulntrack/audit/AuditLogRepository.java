package bg.tues.vulntrack.audit;

import org.springframework.data.repository.Repository;

/** Extends the empty Repository and not JpaRepository, so that there is no method to delete a record. */
public interface AuditLogRepository extends Repository<AuditLog, Long> {

    AuditLog save(AuditLog entry);
}
