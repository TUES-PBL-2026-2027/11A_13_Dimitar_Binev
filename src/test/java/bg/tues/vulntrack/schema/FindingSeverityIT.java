package bg.tues.vulntrack.schema;

import static org.assertj.core.api.Assertions.assertThat;

import bg.tues.vulntrack.PostgresIntegrationTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

/** Severity levels and the finding_severity view. Every test is rolled back. */
@Transactional
class FindingSeverityIT extends PostgresIntegrationTest {

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void everyScoreFromZeroToTenHasExactlyOneLevel() {
        Integer scoresWithOneLevel = jdbc.queryForObject("""
                SELECT count(*)
                FROM generate_series(0.0, 10.0, 0.1) AS score
                WHERE (SELECT count(*) FROM severity_level WHERE score BETWEEN min_score AND max_score) = 1
                """, Integer.class);

        assertThat(scoresWithOneLevel).isEqualTo(101);
    }

    @ParameterizedTest
    @CsvSource({
        "0.0, NONE", "0.1, LOW", "3.9, LOW", "4.0, MEDIUM", "6.9, MEDIUM",
        "7.0, HIGH", "8.9, HIGH", "9.0, CRITICAL", "10.0, CRITICAL"
    })
    void viewShowsSeverityOfFinding(String score, String expectedSeverity) {
        SchemaTestData data = new SchemaTestData(jdbc);
        long userId = data.insertUser("user@example.com", "ANALYST");
        data.insertVector(SchemaTestData.VECTOR, score);
        long findingId = data.insertFinding(
                data.insertAsset("server-1", userId),
                data.insertVulnerability("CVE-2021-44228", SchemaTestData.VECTOR));

        String severity = jdbc.queryForObject(
                "SELECT severity FROM finding_severity WHERE finding_id = ?", String.class, findingId);

        assertThat(severity).isEqualTo(expectedSeverity);
    }
}
