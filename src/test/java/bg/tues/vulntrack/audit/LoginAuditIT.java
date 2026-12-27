package bg.tues.vulntrack.audit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import bg.tues.vulntrack.PostgresIntegrationTest;
import bg.tues.vulntrack.user.AuthService;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.AuthenticationException;

/**
 * Every login leaves a record that stays after the transaction. The tests are not rolled back, and the
 * application may not delete audit records, so each test looks only at the records added after its start.
 */
class LoginAuditIT extends PostgresIntegrationTest {

    @Autowired
    private AuthService authService;

    @Autowired
    private JdbcTemplate jdbc;

    private long lastIdBefore;
    private long adminId;

    @BeforeEach
    void rememberLastRecord() {
        lastIdBefore = jdbc.queryForObject("SELECT coalesce(max(id), 0) FROM audit_log", Long.class);
        adminId = jdbc.queryForObject("SELECT id FROM app_user WHERE email = ?", Long.class, ADMIN_EMAIL);
    }

    @AfterEach
    void activateAdmin() {
        jdbc.update("UPDATE app_user SET active = true, failed_login_attempts = 0, locked_until = NULL"
                + " WHERE id = ?", adminId);
    }

    @Test
    void successfulLoginIsRecorded() {
        authService.login(ADMIN_EMAIL, ADMIN_PASSWORD);

        assertThat(onlyNewRecord())
                .containsEntry("action", "LOGIN_SUCCEEDED")
                .containsEntry("actor_id", adminId)
                .containsEntry("details", null);
    }

    @Test
    void wrongPasswordIsRecordedWithTheUserAndTheEmail() {
        assertRefused(ADMIN_EMAIL, "wrong-password");

        assertThat(onlyNewRecord())
                .containsEntry("action", "LOGIN_FAILED")
                .containsEntry("actor_id", adminId)
                .containsEntry("details", ADMIN_EMAIL);
    }

    @Test
    void unknownEmailIsRecordedWithoutUser() {
        assertRefused("missing@example.com", "any-password");

        assertThat(onlyNewRecord())
                .containsEntry("action", "LOGIN_FAILED")
                .containsEntry("actor_id", null)
                .containsEntry("details", "missing@example.com");
    }

    @Test
    void refusedLoginOfDeactivatedUserIsRecorded() {
        jdbc.update("UPDATE app_user SET active = false WHERE id = ?", adminId);

        assertRefused(ADMIN_EMAIL, ADMIN_PASSWORD);

        assertThat(onlyNewRecord()).containsEntry("action", "LOGIN_FAILED").containsEntry("actor_id", adminId);
    }

    @Test
    void fifthWrongPasswordAlsoRecordsTheLock() {
        jdbc.update("UPDATE app_user SET failed_login_attempts = 4 WHERE id = ?", adminId);

        assertRefused(ADMIN_EMAIL, "wrong-password");
        assertRefused(ADMIN_EMAIL, "wrong-password");

        assertThat(jdbc.queryForList("SELECT action FROM audit_log WHERE id > ? ORDER BY id", String.class,
                lastIdBefore)).containsExactly("LOGIN_FAILED", "ACCOUNT_LOCKED", "LOGIN_FAILED");
    }

    @Test
    void recordHasTheTimeOfTheLogin() {
        authService.login(ADMIN_EMAIL, ADMIN_PASSWORD);

        Instant occurredAt = jdbc.queryForObject(
                "SELECT occurred_at FROM audit_log WHERE id = ?", Timestamp.class, onlyNewRecord().get("id"))
                .toInstant();
        assertThat(Duration.between(occurredAt, Instant.now())).isBetween(Duration.ZERO, Duration.ofMinutes(1));
    }

    private void assertRefused(String email, String password) {
        assertThatThrownBy(() -> authService.login(email, password)).isInstanceOf(AuthenticationException.class);
    }

    private Map<String, Object> onlyNewRecord() {
        List<Map<String, Object>> records =
                jdbc.queryForList("SELECT * FROM audit_log WHERE id > ? ORDER BY id", lastIdBefore);
        assertThat(records).hasSize(1);
        return records.getFirst();
    }
}
