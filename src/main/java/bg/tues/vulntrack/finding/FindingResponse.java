package bg.tues.vulntrack.finding;

import bg.tues.vulntrack.vulnerability.Severity;
import java.math.BigDecimal;

public record FindingResponse(
        Long id, Long assetId, String assetName, Long vulnerabilityId, String cveId, String title,
        BigDecimal baseScore, Severity severity, FindingStatus status, BigDecimal riskScore,
        RiskStrategyType riskStrategy) {
}
