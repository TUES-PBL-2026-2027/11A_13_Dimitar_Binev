package bg.tues.vulntrack.finding;

import bg.tues.vulntrack.asset.Asset;
import bg.tues.vulntrack.asset.AssetRepository;
import bg.tues.vulntrack.common.ConflictException;
import bg.tues.vulntrack.common.CurrentUser;
import bg.tues.vulntrack.common.InvalidInputException;
import bg.tues.vulntrack.common.NotFoundException;
import bg.tues.vulntrack.vulnerability.Severity;
import bg.tues.vulntrack.vulnerability.SeverityLevelRepository;
import bg.tues.vulntrack.vulnerability.Vulnerability;
import bg.tues.vulntrack.vulnerability.VulnerabilityRepository;
import java.math.BigDecimal;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class FindingService {

    private static final Sort HIGHEST_RISK_FIRST = Sort.by(Sort.Order.desc("riskScore"), Sort.Order.asc("id"));

    private final AssetRepository assetRepository;
    private final VulnerabilityRepository vulnerabilityRepository;
    private final FindingRepository findingRepository;
    private final SeverityLevelRepository severityLevelRepository;
    private final RiskScoringStrategy riskStrategy;
    private final CurrentUser currentUser;
    private final ApplicationEventPublisher eventPublisher;

    public FindingService(
            AssetRepository assetRepository, VulnerabilityRepository vulnerabilityRepository,
            FindingRepository findingRepository, SeverityLevelRepository severityLevelRepository,
            RiskScoringStrategy riskStrategy, CurrentUser currentUser, ApplicationEventPublisher eventPublisher) {
        this.assetRepository = assetRepository;
        this.vulnerabilityRepository = vulnerabilityRepository;
        this.findingRepository = findingRepository;
        this.severityLevelRepository = severityLevelRepository;
        this.riskStrategy = riskStrategy;
        this.currentUser = currentUser;
        this.eventPublisher = eventPublisher;
    }

    @Transactional(readOnly = true)
    public Page<FindingResponse> list(FindingFilter filter, Pageable page) {
        return findingRepository.search(
                filter, PageRequest.of(page.getPageNumber(), page.getPageSize(), HIGHEST_RISK_FIRST));
    }

    @Transactional
    public FindingResponse create(Long assetId, FindingRequest request) {
        Asset asset = assetRepository.findById(assetId)
                .orElseThrow(() -> new NotFoundException("Активът не съществува."));
        Vulnerability vulnerability = vulnerabilityRepository.findById(request.vulnerabilityId())
                .orElseThrow(() -> new InvalidInputException("Избраната уязвимост не съществува."));
        if (findingRepository.existsByAssetIdAndVulnerabilityId(asset.getId(), vulnerability.getId())) {
            throw new ConflictException("Тази уязвимост вече е свързана с актива.");
        }

        BigDecimal baseScore = vulnerability.getCvssVector().getBaseScore();
        Finding finding = new Finding(asset, vulnerability);
        finding.assignRisk(riskStrategy.score(baseScore, asset), riskStrategy.type());
        findingRepository.save(finding);

        eventPublisher.publishEvent(new FindingCreated(currentUser.id(), finding.getId(),
                asset.getName() + ": " + vulnerability.getCveId() + ", риск " + finding.getRiskScore()));
        Severity severity = severityLevelRepository.findByScore(baseScore).orElseThrow().getCode();
        return new FindingResponse(
                finding.getId(), asset.getId(), asset.getName(), vulnerability.getId(), vulnerability.getCveId(),
                vulnerability.getTitle(), baseScore, severity, finding.getStatus(), finding.getRiskScore(),
                finding.getRiskStrategy());
    }
}
