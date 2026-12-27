package bg.tues.vulntrack.finding;

import bg.tues.vulntrack.asset.Asset;
import bg.tues.vulntrack.common.BaseEntity;
import bg.tues.vulntrack.vulnerability.Vulnerability;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import java.math.BigDecimal;

/** The fact that an asset has a vulnerability. The risk is calculated once, when the finding is created. */
@Entity
public class Finding extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "asset_id", nullable = false)
    private Asset asset;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "vulnerability_id", nullable = false)
    private Vulnerability vulnerability;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private FindingStatus status = FindingStatus.OPEN;

    @Column(nullable = false, precision = 5, scale = 2)
    private BigDecimal riskScore;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private RiskStrategyType riskStrategy;

    /** For Hibernate only. */
    protected Finding() {
    }

    public Finding(Asset asset, Vulnerability vulnerability) {
        this.asset = asset;
        this.vulnerability = vulnerability;
    }

    public void assignRisk(BigDecimal score, RiskStrategyType type) {
        this.riskScore = score;
        this.riskStrategy = type;
    }

    public void updateStatus(FindingStatus status) {
        this.status = status;
    }

    public Asset getAsset() {
        return asset;
    }

    public Vulnerability getVulnerability() {
        return vulnerability;
    }

    public FindingStatus getStatus() {
        return status;
    }

    public BigDecimal getRiskScore() {
        return riskScore;
    }

    public RiskStrategyType getRiskStrategy() {
        return riskStrategy;
    }
}
