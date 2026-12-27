package bg.tues.vulntrack.asset;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import bg.tues.vulntrack.PostgresIntegrationTest;
import bg.tues.vulntrack.common.Role;
import bg.tues.vulntrack.user.AppUser;
import bg.tues.vulntrack.user.AppUserDetails;
import bg.tues.vulntrack.user.UserRepository;
import jakarta.persistence.EntityManager;
import java.net.InetAddress;
import java.util.HashMap;
import java.util.Map;
import org.hibernate.Hibernate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Pageable;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

/** Managing assets through the API as ANALYST. Every test is rolled back. */
@Transactional
class AssetControllerIT extends PostgresIntegrationTest {

    private static final String ASSETS = "/api/v1/assets";

    @Autowired
    private MockMvc mvc;

    @Autowired
    private JsonMapper json;

    @Autowired
    private AssetRepository assetRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private JdbcTemplate jdbc;

    private AppUser analyst;
    private Asset server;

    @BeforeEach
    void addAssets() {
        analyst = userRepository.save(new AppUser("analyst@example.com", "Анна", "hash", Role.ANALYST));
        server = assetRepository.save(new Asset(
                "server", AssetType.SERVER, InetAddress.ofLiteral("10.0.0.1"), null, analyst, 5, true));
        assetRepository.save(new Asset("database", AssetType.DATABASE, null, "db.local", analyst, 5, false));
        assetRepository.saveAndFlush(new Asset("web", AssetType.WEB_APP, null, "web.local", analyst, 2, true));
    }

    @Test
    void createdAssetIsSavedAndRecorded() throws Exception {
        send(post(ASSETS), request(Map.of("name", "new", "ipAddress", "2001:db8::1", "hostname", "")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("new"))
                .andExpect(jsonPath("$.ipAddress").value("2001:db8:0:0:0:0:0:1"))
                .andExpect(jsonPath("$.hostname").isEmpty())
                .andExpect(jsonPath("$.ownerName").value("Анна"));

        assertThat(lastAudit()).containsEntry("actor_id", analyst.getId())
                .containsEntry("action", "CREATE")
                .containsEntry("entity_type", "ASSET").containsEntry("details", "new");
    }

    @Test
    void invalidIpAddressIsBadRequest() throws Exception {
        send(post(ASSETS), request(Map.of("ipAddress", "999.1.1.1")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.ipAddress").value("IP адресът не е валиден."));
    }

    @Test
    void assetWithoutAddressIsBadRequest() throws Exception {
        send(post(ASSETS), request(Map.of("ipAddress", "", "hostname", "")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Въведете поне едно от IP адрес и hostname."));
        send(put(ASSETS + "/{id}", server.getId()), request(Map.of("ipAddress", "")))
                .andExpect(status().isBadRequest());
    }

    @Test
    void emptyRequestListsAllMissingFields() throws Exception {
        send(post(ASSETS), Map.of())
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.length()").value(5));
    }

    @ParameterizedTest
    @CsvSource({"criticality, 0", "criticality, 6", "hostname, a b", "type, PRINTER", "name, a\7b", "ownerId, 0"})
    void invalidFieldIsBadRequest(String field, String value) throws Exception {
        send(post(ASSETS), request(Map.of(field, value))).andExpect(status().isBadRequest());
    }

    @Test
    void numbersAreNotGuessed() throws Exception {
        send(post(ASSETS), request(Map.of("type", 0))).andExpect(status().isBadRequest());
        send(post(ASSETS), request(Map.of("criticality", 3.7))).andExpect(status().isBadRequest());
        send(post(ASSETS), request(Map.of("internetFacing", 1))).andExpect(status().isBadRequest());
    }

    @Test
    void deactivatedOwnerCannotBeChosenButMayStay() throws Exception {
        AppUser former = userRepository.save(new AppUser("former@example.com", "Бивш", "hash", Role.ANALYST));
        former.update("Бивш", Role.ANALYST, false);
        send(post(ASSETS), request(Map.of("ownerId", former.getId()))).andExpect(status().isBadRequest());

        server.update("server", AssetType.SERVER, server.getIpAddress(), null, former, 5, true);
        assetRepository.flush();
        send(put(ASSETS + "/{id}", server.getId()), request(Map.of("name", "server", "ownerId", former.getId())))
                .andExpect(status().isOk());
    }

    @Test
    void takenNameIsConflict() throws Exception {
        send(post(ASSETS), request(Map.of("name", " server "))).andExpect(status().isConflict());
        send(put(ASSETS + "/{id}", server.getId()), request(Map.of("name", "web"))).andExpect(status().isConflict());
    }

    @Test
    void updateReplacesTheAssetAndRecordsTheDifference() throws Exception {
        send(put(ASSETS + "/{id}", server.getId()),
                request(Map.of("name", "server", "ipAddress", "", "hostname", "srv.local", "criticality", 3)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ipAddress").isEmpty())
                .andExpect(jsonPath("$.criticality").value(3));

        assertThat(lastAudit()).containsEntry("action", "UPDATE").containsEntry("details",
                "server: IP адрес: 10.0.0.1 → няма; hostname: няма → srv.local; критичност: 5 → 3; "
                        + "достъпен от интернет: да → не");
    }

    @Test
    void deletedAssetIsGoneAndRecorded() throws Exception {
        perform(delete(ASSETS + "/{id}", server.getId())).andExpect(status().isNoContent());

        perform(get(ASSETS + "/{id}", server.getId())).andExpect(status().isNotFound());
        assertThat(lastAudit()).containsEntry("action", "DELETE").containsEntry("entity_id", server.getId());
    }

    @Test
    void missingAssetIsNotFound() throws Exception {
        perform(get(ASSETS + "/0")).andExpect(status().isNotFound());
        perform(delete(ASSETS + "/0")).andExpect(status().isNotFound());
        send(put(ASSETS + "/0"), request(Map.of())).andExpect(status().isNotFound());
    }

    @ParameterizedTest
    @CsvSource({
        "'',                         'database,server,web'",
        "type=SERVER,                server",
        "criticality=5,              'database,server'",
        "type=WEB_APP&criticality=5, ''"
    })
    void listIsFilteredAndSortedByName(String query, String expectedNames) throws Exception {
        String body = perform(get(ASSETS + "?" + query)).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        assertThat(json.readTree(body).get("content").valueStream().map(asset -> asset.get("name").asString()))
                .containsExactly(expectedNames.isEmpty() ? new String[0] : expectedNames.split(","));
    }

    @Test
    void listIsPaged() throws Exception {
        perform(get(ASSETS + "?size=2&page=1"))
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.page.totalElements").value(3));
    }

    @Test
    void wrongFilterIsExplainedWithoutJavaNames() throws Exception {
        perform(get(ASSETS + "?type=PRINTER"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.type").value("Невалидна стойност."));
    }

    @Test
    void ownersAreLoadedTogetherWithTheList() {
        entityManager.flush();
        entityManager.clear();

        assertThat(assetRepository.search(new AssetFilter(null, null), Pageable.ofSize(10)))
                .hasSize(3)
                .allMatch(asset -> Hibernate.isInitialized(asset.getOwner()));
    }

    @Test
    void changeBasedOnAnOldVersionIsConflict() throws Exception {
        String read = perform(get(ASSETS + "/{id}", server.getId())).andReturn().getResponse().getContentAsString();
        String version = json.readTree(read).get("updatedAt").asString();
        Map<String, Object> first = request(Map.of("name", "server", "criticality", 1, "updatedAt", version));
        Map<String, Object> second = request(Map.of("name", "server", "criticality", 2, "updatedAt", version));

        String changed = send(put(ASSETS + "/{id}", server.getId()), first).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        send(put(ASSETS + "/{id}", server.getId()), second)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail")
                        .value("Активът беше променен от друг. Презаредете и опитайте отново."));

        second.put("updatedAt", json.readTree(changed).get("updatedAt").asString());
        send(put(ASSETS + "/{id}", server.getId()), second).andExpect(status().isOk());
        second.remove("updatedAt");
        send(put(ASSETS + "/{id}", server.getId()), second).andExpect(status().isBadRequest());
    }

    @Test
    void newOwnerWithTheSameNameIsRecorded() throws Exception {
        AppUser namesake = userRepository.save(new AppUser("anna2@example.com", "Анна", "hash", Role.ANALYST));

        send(put(ASSETS + "/{id}", server.getId()), request(Map.of("name", "server", "ipAddress", "10.0.0.1",
                "internetFacing", true, "ownerId", namesake.getId()))).andExpect(status().isOk());

        assertThat(lastAudit()).containsEntry("details", "server: собственик: Анна (№%d) → Анна (№%d)"
                .formatted(analyst.getId(), namesake.getId()));
    }

    /** A valid request, with the given fields replaced. */
    private Map<String, Object> request(Map<String, Object> changes) {
        Map<String, Object> request = new HashMap<>(Map.of(
                "name", "asset", "type", "SERVER", "ipAddress", "10.0.0.9", "ownerId", analyst.getId(),
                "criticality", 5, "internetFacing", false, "updatedAt", server.getUpdatedAt()));
        request.putAll(changes);
        return request;
    }

    private ResultActions send(MockHttpServletRequestBuilder request, Map<String, ?> body) throws Exception {
        return perform(request.contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body)));
    }

    private ResultActions perform(MockHttpServletRequestBuilder request) throws Exception {
        return mvc.perform(request.with(user(new AppUserDetails(analyst))).with(csrfToken()));
    }

    private Map<String, Object> lastAudit() {
        return jdbc.queryForMap("SELECT * FROM audit_log ORDER BY id DESC LIMIT 1");
    }
}
