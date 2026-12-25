package bg.tues.vulntrack.schema;

import org.springframework.jdbc.core.JdbcTemplate;

/** Inserts valid rows, so that each test has to spell out only the invalid one. */
class SchemaTestData {

    static final String VECTOR = "CVSS:3.1/AV:N/AC:L/PR:N/UI:N/S:U/C:H/I:H/A:H";

    private final JdbcTemplate jdbc;

    SchemaTestData(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    long insertUser(String email, String role) {
        return insert("""
                INSERT INTO app_user (email, full_name, password_hash, role, created_at, updated_at)
                VALUES (?, 'Test User', 'hash', ?, now(), now()) RETURNING id""", email, role);
    }

    long insertAsset(String name, long ownerId) {
        return insert("""
                INSERT INTO asset (name, asset_type, ip_address, owner_id, criticality, created_at, updated_at)
                VALUES (?, 'SERVER', '10.0.0.1', ?, 3, now(), now()) RETURNING id""", name, ownerId);
    }

    void insertVector(String vector, String baseScore) {
        jdbc.update("INSERT INTO cvss_vector (vector, base_score) VALUES (?, ?::numeric)", vector, baseScore);
    }

    long insertVulnerability(String cveId, String vector) {
        return insert("""
                INSERT INTO vulnerability (cve_id, title, cvss_vector, created_at, updated_at)
                VALUES (?, 'Test vulnerability', ?, now(), now()) RETURNING id""", cveId, vector);
    }

    long insertFinding(long assetId, long vulnerabilityId) {
        return insert("""
                INSERT INTO finding (asset_id, vulnerability_id, risk_score, risk_strategy, created_at, updated_at)
                VALUES (?, ?, 98, 'CVSS_ONLY', now(), now()) RETURNING id""", assetId, vulnerabilityId);
    }

    long insertTask(long findingId, long userId, String status) {
        return insert("""
                INSERT INTO remediation_task
                    (finding_id, assignee_id, created_by, status, due_date, created_at, updated_at)
                VALUES (?, ?, ?, ?, current_date, now(), now()) RETURNING id""", findingId, userId, userId, status);
    }

    long insertHistory(long taskId, long userId, String oldStatus, String newStatus) {
        return insert("""
                INSERT INTO task_status_history (task_id, changed_by, old_status, new_status, changed_at)
                VALUES (?, ?, ?, ?, now()) RETURNING id""", taskId, userId, oldStatus, newStatus);
    }

    long insertAudit(String entityType, Long entityId) {
        return insert("""
                INSERT INTO audit_log (action, entity_type, entity_id, occurred_at)
                VALUES ('TEST', ?, ?, now()) RETURNING id""", entityType, entityId);
    }

    private long insert(String sql, Object... values) {
        return jdbc.queryForObject(sql, Long.class, values);
    }
}
