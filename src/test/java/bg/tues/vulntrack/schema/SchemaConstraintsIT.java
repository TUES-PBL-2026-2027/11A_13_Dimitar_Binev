package bg.tues.vulntrack.schema;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import bg.tues.vulntrack.PostgresIntegrationTest;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

/** The database itself rejects invalid data. Every test is rolled back. */
@Transactional
class SchemaConstraintsIT extends PostgresIntegrationTest {

    @Autowired
    private JdbcTemplate jdbc;

    private SchemaTestData data;
    private long userId;
    private long assetId;
    private long vulnerabilityId;
    private long findingId;

    @BeforeEach
    void insertValidRows() {
        data = new SchemaTestData(jdbc);
        userId = data.insertUser("user@example.com", "ANALYST");
        assetId = data.insertAsset("server-1", userId);
        data.insertVector(SchemaTestData.VECTOR, "9.8");
        vulnerabilityId = data.insertVulnerability("CVE-2021-44228", SchemaTestData.VECTOR);
        findingId = data.insertFinding(assetId, vulnerabilityId);
    }

    @Test
    void rejectsEmailWithCapitalLetters() {
        assertRejectedBy("ck_app_user_email_lowercase", () -> data.insertUser("Other@example.com", "ANALYST"));
    }

    @Test
    void rejectsDuplicateEmail() {
        assertRejectedBy("uq_app_user_email", () -> data.insertUser("user@example.com", "ADMIN"));
    }

    @Test
    void rejectsUnknownRole() {
        assertRejectedBy("ck_app_user_role", () -> data.insertUser("other@example.com", "ROOT"));
    }

    @Test
    void rejectsMissingRequiredValue() {
        assertRejectedBy("null value in column \"full_name\"",
                () -> jdbc.update("UPDATE app_user SET full_name = NULL"));
    }

    @Test
    void rejectsAssetWithoutAddress() {
        assertRejectedBy("ck_asset_has_address", () -> jdbc.update("UPDATE asset SET ip_address = NULL"));
    }

    @Test
    void rejectsInvalidIpAddress() {
        assertRejectedBy("invalid input syntax for type inet",
                () -> jdbc.update("UPDATE asset SET ip_address = '999.1.1.1'"));
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 6})
    void rejectsCriticalityOutsideOneToFive(int criticality) {
        assertRejectedBy("ck_asset_criticality", () -> jdbc.update("UPDATE asset SET criticality = ?", criticality));
    }

    @ParameterizedTest
    @ValueSource(strings = {"CVE-21-1234", "CVE-2021-123", "cve-2021-1234", "CVE-2021-1234x"})
    void rejectsInvalidCveId(String cveId) {
        assertRejectedBy("ck_vulnerability_cve_id",
                () -> data.insertVulnerability(cveId, SchemaTestData.VECTOR));
    }

    @Test
    void rejectsVectorOfAnotherCvssVersion() {
        assertRejectedBy("ck_cvss_vector_version", () -> data.insertVector("CVSS:3.0/AV:N", "5.0"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"-0.1", "10.1"})
    void rejectsBaseScoreOutsideZeroToTen(String score) {
        assertRejectedBy("ck_cvss_vector_base_score", () -> data.insertVector("CVSS:3.1/AV:L", score));
    }

    @ParameterizedTest
    @ValueSource(strings = {"-0.01", "100.01"})
    void rejectsRiskOutsideZeroToHundred(String risk) {
        assertRejectedBy("ck_finding_risk_score",
                () -> jdbc.update("UPDATE finding SET risk_score = ?::numeric", risk));
    }

    @Test
    void rejectsSameVulnerabilityTwiceOnOneAsset() {
        assertRejectedBy("uq_finding_asset_vulnerability", () -> data.insertFinding(assetId, vulnerabilityId));
    }

    @ParameterizedTest
    @ValueSource(strings = {"OPEN", "IN_PROGRESS", "FIXED", "REOPENED"})
    void rejectsSecondTaskWhileOneIsUnfinished(String status) {
        data.insertTask(findingId, userId, status);

        assertRejectedBy("uq_remediation_task_one_open_per_finding",
                () -> data.insertTask(findingId, userId, "OPEN"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"VERIFIED", "RISK_ACCEPTED"})
    void allowsNewTaskAfterFinishedOne(String status) {
        data.insertTask(findingId, userId, status);

        assertThatCode(() -> data.insertTask(findingId, userId, "OPEN")).doesNotThrowAnyException();
    }

    @Test
    void rejectsHistoryWithoutChange() {
        long taskId = data.insertTask(findingId, userId, "OPEN");

        assertRejectedBy("ck_task_status_history_status_changed",
                () -> data.insertHistory(taskId, userId, "OPEN", "OPEN"));
    }

    @Test
    void rejectsAcceptedRiskWithoutReason() {
        long taskId = data.insertTask(findingId, userId, "OPEN");

        assertRejectedBy("ck_task_status_history_accept_reason",
                () -> data.insertHistory(taskId, userId, "OPEN", "RISK_ACCEPTED"));
    }

    @Test
    void rejectsUndoingTheSameChangeTwice() {
        long taskId = data.insertTask(findingId, userId, "OPEN");
        long changeId = data.insertHistory(taskId, userId, "OPEN", "IN_PROGRESS");
        insertUndo(taskId, changeId);

        assertRejectedBy("uq_task_status_history_undo_of", () -> insertUndo(taskId, changeId));
    }

    @Test
    void rejectsAuditEntityTypeWithoutId() {
        assertRejectedBy("ck_audit_log_entity", () -> data.insertAudit("ASSET", null));
    }

    @Test
    void rejectsOverlappingSeverityRanges() {
        assertRejectedBy("ex_severity_level_no_overlap",
                () -> jdbc.update("UPDATE severity_level SET max_score = 4.5 WHERE code = 'LOW'"));
    }

    @ParameterizedTest
    @CsvSource({
        "app_user WHERE email = 'user@example.com', fk_asset_owner",
        "asset, fk_finding_asset",
        "vulnerability, fk_finding_vulnerability",
        "cvss_vector, fk_vulnerability_cvss_vector"
    })
    void rejectsDeletingReferencedRow(String rows, String constraint) {
        assertRejectedBy(constraint, () -> jdbc.update("DELETE FROM " + rows));
    }

    private void insertUndo(long taskId, long changeId) {
        jdbc.update("""
                INSERT INTO task_status_history (task_id, changed_by, old_status, new_status, undo_of_id, changed_at)
                VALUES (?, ?, 'IN_PROGRESS', 'OPEN', ?, now())""", taskId, userId, changeId);
    }

    private static void assertRejectedBy(String expectedInMessage, ThrowingCallable statement) {
        assertThatThrownBy(statement)
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining(expectedInMessage);
    }
}
