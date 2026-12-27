package bg.tues.vulntrack.finding;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import bg.tues.vulntrack.PostgresIntegrationTest;
import bg.tues.vulntrack.asset.Asset;
import bg.tues.vulntrack.asset.AssetRepository;
import bg.tues.vulntrack.asset.AssetType;
import bg.tues.vulntrack.common.Role;
import bg.tues.vulntrack.user.AppUser;
import bg.tues.vulntrack.user.AppUserDetails;
import bg.tues.vulntrack.user.UserRepository;
import bg.tues.vulntrack.vulnerability.CvssVectorRepository;
import bg.tues.vulntrack.vulnerability.Vulnerability;
import bg.tues.vulntrack.vulnerability.VulnerabilityRepository;
import jakarta.persistence.EntityManager;
import java.math.BigDecimal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

/** Linking vulnerabilities to assets through the API as ANALYST. Every test is rolled back. */
@Transactional
class FindingControllerIT extends PostgresIntegrationTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private JsonMapper json;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private AssetRepository assetRepository;

    @Autowired
    private CvssVectorRepository vectorRepository;

    @Autowired
    private VulnerabilityRepository vulnerabilityRepository;

    @Autowired
    private FindingRepository findingRepository;

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private JdbcTemplate jdbc;

    private AppUser analyst;
    private Asset server;
    private Asset laptop;
    private Vulnerability critical;
    private Vulnerability medium;

    @BeforeEach
    void addAssetsAndVulnerabilities() {
        analyst = userRepository.save(new AppUser("analyst@example.com", "Анна", "hash", Role.ANALYST));
        server = assetRepository.save(new Asset("server", AssetType.SERVER, null, "server", analyst, 5, true));
        laptop = assetRepository.save(new Asset("laptop", AssetType.WORKSTATION, null, "laptop", analyst, 1, false));
        critical = addVulnerability("CVE-2021-44228", "CVSS:3.1/AV:N/AC:L/PR:N/UI:N/S:U/C:H/I:H/A:H", "9.8");
        medium = addVulnerability("CVE-2020-0001", "CVSS:3.1/AV:N/AC:L/PR:N/UI:R/S:C/C:L/I:L/A:N", "6.1");
    }

    @Test
    void createdFindingHasTheRiskOfTheDefaultStrategy() throws Exception {
        create(server, critical)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.assetName").value("server"))
                .andExpect(jsonPath("$.cveId").value("CVE-2021-44228"))
                .andExpect(jsonPath("$.severity").value("CRITICAL"))
                .andExpect(jsonPath("$.status").value("OPEN"))
                .andExpect(jsonPath("$.riskScore").value(98.0))
                .andExpect(jsonPath("$.riskStrategy").value("ASSET_WEIGHTED"));

        assertThat(jdbc.queryForMap("SELECT * FROM audit_log ORDER BY id DESC LIMIT 1"))
                .containsEntry("actor_id", analyst.getId())
                .containsEntry("entity_type", "FINDING")
                .containsEntry("details", "server: CVE-2021-44228, риск 98.00");
    }

    @Test
    void sameVulnerabilityTwiceOnOneAssetIsConflict() throws Exception {
        create(server, critical).andExpect(status().isCreated());

        create(server, critical)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Тази уязвимост вече е свързана с актива."));
        create(laptop, critical).andExpect(status().isCreated());
    }

    @Test
    void assetWithFindingsCannotBeDeleted() throws Exception {
        create(server, critical).andExpect(status().isCreated());
        // Each real request starts without entities in memory; here the test shares one transaction.
        entityManager.flush();
        entityManager.clear();

        perform(delete("/api/v1/assets/{id}", server.getId()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Активът има findings и не може да бъде изтрит."));
    }

    @Test
    void missingAssetOrVulnerabilityIsRefused() throws Exception {
        perform(post("/api/v1/assets/0/findings").contentType(MediaType.APPLICATION_JSON)
                .content("{\"vulnerabilityId\": " + critical.getId() + "}")).andExpect(status().isNotFound());
        perform(post("/api/v1/assets/{id}/findings", server.getId()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"vulnerabilityId\": 0}")).andExpect(status().isBadRequest());
        perform(post("/api/v1/assets/{id}/findings", server.getId()).contentType(MediaType.APPLICATION_JSON)
                .content("{}")).andExpect(status().isBadRequest());
    }

    @ParameterizedTest
    @CsvSource({
        "'',                             '98.0,61.0,19.6'",
        "severity=CRITICAL,              '98.0,19.6'",
        "status=RESOLVED,                19.6",
        "severity=CRITICAL&status=OPEN,  98.0",
        "severity=LOW,                   ''"
    })
    void listIsFilteredWithTheHighestRiskFirst(String query, String expectedRisks) throws Exception {
        create(laptop, critical);
        create(server, medium);
        create(server, critical);
        findingRepository.findAll().stream()
                .filter(finding -> finding.getAsset().getId().equals(laptop.getId()))
                .forEach(finding -> finding.updateStatus(FindingStatus.RESOLVED));

        String body = perform(get("/api/v1/findings?" + query)).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        assertThat(json.readTree(body).get("content").valueStream()
                        .map(finding -> String.valueOf(finding.get("riskScore").asDouble())))
                .containsExactly(expectedRisks.isEmpty() ? new String[0] : expectedRisks.split(","));
    }

    @Test
    void wrongFilterIsBadRequest() throws Exception {
        perform(get("/api/v1/findings?severity=HUGE")).andExpect(status().isBadRequest());
    }

    private Vulnerability addVulnerability(String cveId, String vector, String score) {
        vectorRepository.insertIfAbsent(vector, new BigDecimal(score));
        return vulnerabilityRepository.save(
                new Vulnerability(cveId, "Title", null, vectorRepository.findById(vector).orElseThrow()));
    }

    private ResultActions create(Asset asset, Vulnerability vulnerability) throws Exception {
        return perform(post("/api/v1/assets/{id}/findings", asset.getId()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"vulnerabilityId\": " + vulnerability.getId() + "}"));
    }

    private ResultActions perform(MockHttpServletRequestBuilder request) throws Exception {
        return mvc.perform(request.with(user(new AppUserDetails(analyst))).with(csrfToken()));
    }
}
