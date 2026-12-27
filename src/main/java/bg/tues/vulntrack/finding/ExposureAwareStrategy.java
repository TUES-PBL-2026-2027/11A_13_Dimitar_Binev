package bg.tues.vulntrack.finding;

import bg.tues.vulntrack.asset.Asset;
import java.math.BigDecimal;
import java.math.RoundingMode;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/** The asset-weighted risk, × 1.25 for assets reachable from the internet, but at most 100. */
@Component
@ConditionalOnProperty(name = "risk.strategy", havingValue = "EXPOSURE_AWARE")
public class ExposureAwareStrategy implements RiskScoringStrategy {

    private static final BigDecimal INTERNET_FACTOR = new BigDecimal("1.25");
    private static final BigDecimal MAX_RISK = new BigDecimal("100.00");

    private final RiskScoringStrategy assetWeighted = new AssetWeightedStrategy();

    @Override
    public BigDecimal score(BigDecimal cvssScore, Asset asset) {
        BigDecimal risk = assetWeighted.score(cvssScore, asset);
        if (asset.isInternetFacing()) {
            risk = risk.multiply(INTERNET_FACTOR).setScale(2, RoundingMode.HALF_UP);
        }
        return risk.min(MAX_RISK);
    }

    @Override
    public RiskStrategyType type() {
        return RiskStrategyType.EXPOSURE_AWARE;
    }
}
