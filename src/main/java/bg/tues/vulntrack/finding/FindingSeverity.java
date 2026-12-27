package bg.tues.vulntrack.finding;

import bg.tues.vulntrack.vulnerability.Severity;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import java.math.BigDecimal;
import org.hibernate.annotations.Immutable;

/** A row of the database view finding_severity, which matches the score of a finding to a severity level. */
@Entity
@Immutable
public class FindingSeverity {

    @Id
    private Long findingId;

    private BigDecimal baseScore;

    @Enumerated(EnumType.STRING)
    private Severity severity;

    /** For Hibernate only. */
    protected FindingSeverity() {
    }
}
