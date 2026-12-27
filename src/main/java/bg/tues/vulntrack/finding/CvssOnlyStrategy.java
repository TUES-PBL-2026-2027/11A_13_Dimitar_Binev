package bg.tues.vulntrack.finding;

import bg.tues.vulntrack.asset.Asset;
import java.math.BigDecimal;
import java.math.RoundingMode;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/** CVSS × 10. The same for every asset. */
@Component
@ConditionalOnProperty(name = "risk.strategy", havingValue = "CVSS_ONLY")
public class CvssOnlyStrategy implements RiskScoringStrategy {

    @Override
    public BigDecimal score(BigDecimal cvssScore, Asset asset) {
        return cvssScore.multiply(BigDecimal.TEN).setScale(2, RoundingMode.HALF_UP);
    }

    @Override
    public RiskStrategyType type() {
        return RiskStrategyType.CVSS_ONLY;
    }
}
