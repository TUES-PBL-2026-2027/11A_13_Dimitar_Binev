package bg.tues.vulntrack.finding;

import static org.assertj.core.api.Assertions.assertThat;

import bg.tues.vulntrack.asset.Asset;
import bg.tues.vulntrack.asset.AssetType;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

class RiskScoringStrategyTest {

    private final ApplicationContextRunner context = new ApplicationContextRunner().withUserConfiguration(
            CvssOnlyStrategy.class, AssetWeightedStrategy.class, ExposureAwareStrategy.class,
            RiskStrategyCheck.class);

    @ParameterizedTest
    @CsvSource({
        // score, criticality, internet, CVSS only, asset weighted, exposure aware
        "0.0,  5, true,   0.00,   0.00,   0.00",
        "10.0, 5, true, 100.00, 100.00, 100.00",
        "10.0, 5, false, 100.00, 100.00, 100.00",
        "9.8,  5, false, 98.00,  98.00,  98.00",
        "9.8,  5, true,  98.00,  98.00, 100.00",
        "9.8,  1, true,  98.00,  19.60,  24.50",
        "7.5,  4, true,  75.00,  60.00,  75.00",
        "7.5,  4, false, 75.00,  60.00,  60.00",
        "6.1,  3, true,  61.00,  36.60,  45.75"
    })
    void eachFormulaGivesItsRisk(BigDecimal score, int criticality, boolean internetFacing, BigDecimal cvssOnly,
            BigDecimal assetWeighted, BigDecimal exposureAware) {
        Asset asset = asset(criticality, internetFacing);

        assertThat(new CvssOnlyStrategy().score(score, asset)).isEqualTo(cvssOnly);
        assertThat(new AssetWeightedStrategy().score(score, asset)).isEqualTo(assetWeighted);
        assertThat(new ExposureAwareStrategy().score(score, asset)).isEqualTo(exposureAware);
    }

    @ParameterizedTest
    @EnumSource
    void settingChoosesTheStrategyAndItsRiskIsAlwaysFromZeroToHundred(RiskStrategyType type) {
        context.withPropertyValues("risk.strategy=" + type).run(started -> {
            RiskScoringStrategy strategy = started.getBean(RiskScoringStrategy.class);
            assertThat(strategy.type()).isEqualTo(type);
            for (int tenths = 0; tenths <= 100; tenths++) {
                for (int criticality = 1; criticality <= 5; criticality++) {
                    BigDecimal score = BigDecimal.valueOf(tenths, 1);
                    assertThat(strategy.score(score, asset(criticality, true)))
                            .isBetween(BigDecimal.ZERO, new BigDecimal("100"));
                    assertThat(strategy.score(score, asset(criticality, false)))
                            .isBetween(BigDecimal.ZERO, new BigDecimal("100"));
                }
            }
        });
    }

    @Test
    void withoutTheSettingTheRiskIsAssetWeighted() {
        context.run(started -> assertThat(started).hasSingleBean(RiskScoringStrategy.class)
                .hasSingleBean(AssetWeightedStrategy.class));
    }

    @ParameterizedTest
    @ValueSource(strings = {"WRONG", "", "CVSS"})
    void unknownSettingStopsTheStartupAndNamesTheSetting(String value) {
        context.withPropertyValues("risk.strategy=" + value).run(failed -> assertThat(failed).getFailure()
                .hasMessageContaining("RISK_STRATEGY")
                .hasMessageContaining("[CVSS_ONLY, ASSET_WEIGHTED, EXPOSURE_AWARE]"));
    }

    private static Asset asset(int criticality, boolean internetFacing) {
        return new Asset("asset", AssetType.SERVER, null, "host", null, criticality, internetFacing);
    }
}
