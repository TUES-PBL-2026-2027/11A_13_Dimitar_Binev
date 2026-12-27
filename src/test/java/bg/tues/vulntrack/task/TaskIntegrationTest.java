package bg.tues.vulntrack.task;

import bg.tues.vulntrack.PostgresIntegrationTest;
import bg.tues.vulntrack.asset.Asset;
import bg.tues.vulntrack.asset.AssetRepository;
import bg.tues.vulntrack.asset.AssetType;
import bg.tues.vulntrack.common.Role;
import bg.tues.vulntrack.finding.Finding;
import bg.tues.vulntrack.finding.FindingRepository;
import bg.tues.vulntrack.finding.RiskStrategyType;
import bg.tues.vulntrack.user.AppUser;
import bg.tues.vulntrack.user.AppUserDetails;
import bg.tues.vulntrack.user.UserRepository;
import bg.tues.vulntrack.vulnerability.CvssVectorRepository;
import bg.tues.vulntrack.vulnerability.Vulnerability;
import bg.tues.vulntrack.vulnerability.VulnerabilityRepository;
import java.math.BigDecimal;
import java.time.Instant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

/** An analyst, an engineer and an asset, on which tests add findings and tasks. */
abstract class TaskIntegrationTest extends PostgresIntegrationTest {

    @Autowired
    protected UserRepository userRepository;

    @Autowired
    protected AssetRepository assetRepository;

    @Autowired
    protected CvssVectorRepository vectorRepository;

    @Autowired
    protected VulnerabilityRepository vulnerabilityRepository;

    @Autowired
    protected FindingRepository findingRepository;

    protected AppUser analyst;
    protected AppUser engineer;
    protected Asset server;

    @BeforeEach
    void addUsersAndAsset() {
        analyst = userRepository.save(new AppUser("analyst@example.com", "Анна", "hash", Role.ANALYST));
        engineer = userRepository.save(new AppUser("engineer@example.com", "Елена", "hash", Role.ENGINEER));
        server = assetRepository.save(new Asset("server", AssetType.SERVER, null, "server", analyst, 5, true));
    }

    @AfterEach
    void logOut() {
        SecurityContextHolder.clearContext();
    }

    /** For tests that call a service directly, without a request. */
    protected static void logIn(AppUser user) {
        AppUserDetails details = new AppUserDetails(user, Instant.now());
        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated(details, null, details.getAuthorities()));
    }

    protected Finding addFinding(String score) {
        String vector = "CVSS:3.1/test-" + score;
        vectorRepository.insertIfAbsent(vector, new BigDecimal(score));
        Vulnerability vulnerability = vulnerabilityRepository.save(new Vulnerability(
                "CVE-2021-44228", "Title", null, vectorRepository.findById(vector).orElseThrow()));
        Finding finding = new Finding(server, vulnerability);
        finding.assignRisk(BigDecimal.TEN, RiskStrategyType.CVSS_ONLY);
        return findingRepository.save(finding);
    }
}
