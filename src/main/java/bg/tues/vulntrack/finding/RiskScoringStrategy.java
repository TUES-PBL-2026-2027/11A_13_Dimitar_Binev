package bg.tues.vulntrack.finding;

import bg.tues.vulntrack.asset.Asset;
import java.math.BigDecimal;

/**
 * Strategy: a formula for the risk of a vulnerability on an asset. The setting risk.strategy decides which
 * implementation Spring creates, so a new formula is a new class and FindingService stays the same.
 */
public interface RiskScoringStrategy {

    /** Returns the risk from 0.00 to 100.00 for a CVSS score from 0.0 to 10.0. */
    BigDecimal score(BigDecimal cvssScore, Asset asset);

    RiskStrategyType type();
}
