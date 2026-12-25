package bg.tues.vulntrack.schema;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import bg.tues.vulntrack.PostgresIntegrationTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

/** What the application's own database user may not do. Every test is rolled back. */
@Transactional
class ApplicationUserRightsIT extends PostgresIntegrationTest {

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void applicationConnectsAsLimitedUser() {
        assertThat(jdbc.queryForObject("SELECT current_user", String.class)).isEqualTo("vulntrack_app");
    }

    @Test
    void canAddAndReadAuditRecords() {
        long id = new SchemaTestData(jdbc).insertAudit(null, null);

        assertThat(jdbc.queryForObject("SELECT action FROM audit_log WHERE id = ?", String.class, id))
                .isEqualTo("TEST");
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "UPDATE audit_log SET action = 'CHANGED'",
        "DELETE FROM audit_log",
        "TRUNCATE audit_log",
        "UPDATE task_status_history SET reason = 'changed'",
        "DELETE FROM task_status_history",
        "TRUNCATE task_status_history",
        "CREATE TABLE extra (id INTEGER)",
        "SELECT * FROM flyway_schema_history"
    })
    void isDeniedPermission(String sql) {
        assertThatThrownBy(() -> jdbc.execute(sql))
                .isInstanceOf(DataAccessException.class)
                .hasMessageContaining("permission denied");
    }

    @ParameterizedTest
    @ValueSource(strings = {"DROP TABLE audit_log", "ALTER TABLE audit_log ADD COLUMN extra INTEGER"})
    void cannotChangeSchema(String sql) {
        assertThatThrownBy(() -> jdbc.execute(sql))
                .isInstanceOf(DataAccessException.class)
                .hasMessageContaining("must be owner of table audit_log");
    }
}
