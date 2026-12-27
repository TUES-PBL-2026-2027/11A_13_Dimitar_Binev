package bg.tues.vulntrack.finding;

import bg.tues.vulntrack.asset.Asset;
import java.math.BigDecimal;
import java.math.RoundingMode;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/** CVSS × criticality of the asset (1 to 5) × 2. Used when the setting is missing. */
@Component
@ConditionalOnProperty(name = "risk.strategy", havingValue = "ASSET_WEIGHTED", matchIfMissing = true)
public class AssetWeightedStrategy implements RiskScoringStrategy {

    @Override
    public BigDecimal score(BigDecimal cvssScore, Asset asset) {
        return cvssScore.multiply(BigDecimal.valueOf(asset.getCriticality() * 2L)).setScale(2, RoundingMode.HALF_UP);
    }

    @Override
    public RiskStrategyType type() {
        return RiskStrategyType.ASSET_WEIGHTED;
    }
}
