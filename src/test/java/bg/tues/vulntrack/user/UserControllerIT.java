package bg.tues.vulntrack.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import bg.tues.vulntrack.PostgresIntegrationTest;
import bg.tues.vulntrack.common.Role;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

/** Managing users through the API. Every test is rolled back. */
@Transactional
class UserControllerIT extends PostgresIntegrationTest {

    private static final String USERS = "/api/v1/users";

    @Autowired
    private MockMvc mvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JdbcTemplate jdbc;

    private AppUser admin;
    private AppUser engineer;

    @BeforeEach
    void addEngineer() {
        admin = userRepository.findByEmail(ADMIN_EMAIL).orElseThrow();
        engineer = userRepository.saveAndFlush(
                new AppUser("engineer@example.com", "Елена Engineer", "{bcrypt}old", Role.ENGINEER));
    }

    @Test
    void createdUserIsSavedWithLowerCaseEmailAndHashedPassword() throws Exception {
        create("Ivan@Example.com", "Иван Иванов", "ANALYST", "password-1")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").value("ivan@example.com"))
                .andExpect(jsonPath("$.fullName").value("Иван Иванов"))
                .andExpect(jsonPath("$.role").value("ANALYST"))
                .andExpect(jsonPath("$.active").value(true))
                .andExpect(content().string(not(containsString("bcrypt"))));

        AppUser saved = userRepository.findByEmail("ivan@example.com").orElseThrow();
        assertThat(saved.getPasswordHash()).startsWith("{bcrypt}");
        assertThat(passwordEncoder.matches("password-1", saved.getPasswordHash())).isTrue();
    }

    @Test
    void emailTakenInAnotherCaseIsConflict() throws Exception {
        create("ENGINEER@example.com", "Друг", "ENGINEER", "password-1")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Вече има потребител с този имейл."));
    }

    @Test
    void spacesAroundTheTextAreRemoved() throws Exception {
        create("  ivan@example.com ", " Иван ", "ANALYST", "password-1")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").value("ivan@example.com"))
                .andExpect(jsonPath("$.fullName").value("Иван"));
    }

    /** İ becomes two characters in lower case, so 60 of them are more than the 100 that fit. */
    @Test
    void emailThatIsTooLongInLowerCaseIsBadRequest() throws Exception {
        create("İ".repeat(60) + "@x.bg", "Име", "ANALYST", "password-1")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.email").exists());
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "\"0\"", "1.0", "true"})
    void roleIsAcceptedOnlyByName(String role) throws Exception {
        update(engineer.getId(), "{\"role\": " + role + "}").andExpect(status().isBadRequest());
    }

    @Test
    void emptyRequestListsAllMissingFields() throws Exception {
        send(post(USERS), "{}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.email").value("Въведете имейл."))
                .andExpect(jsonPath("$.errors.fullName").value("Въведете име."))
                .andExpect(jsonPath("$.errors.role").value("Изберете роля."))
                .andExpect(jsonPath("$.errors.password").value("Въведете парола."));
    }

    @ParameterizedTest
    @CsvSource({
        "not-an-email,          Име,        ANALYST",
        "ok@example.com,        Име\\u0000, ANALYST",
        "a\\u0000@example.com,  Име,        ANALYST",
        "ok@example.com,        Име,        ROOT"
    })
    void invalidUserIsBadRequest(String email, String fullName, String role) throws Exception {
        create(email, fullName, role, "password-1").andExpect(status().isBadRequest());
    }

    @ParameterizedTest
    @CsvSource({"a, 7, 400", "a, 8, 201", "a, 72, 201", "a, 73, 400", "я, 36, 201", "я, 37, 400"})
    void passwordLengthIsLimited(String letter, int count, int expectedStatus) throws Exception {
        create("ok@example.com", "Име", "ANALYST", letter.repeat(count)).andExpect(status().is(expectedStatus));
    }

    @Test
    void updateChangesOnlyTheSentFields() throws Exception {
        update(engineer.getId(), "{\"role\": \"ANALYST\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("ANALYST"))
                .andExpect(jsonPath("$.fullName").value("Елена Engineer"))
                .andExpect(jsonPath("$.active").value(true));

        assertThat(engineer.getPasswordHash()).isEqualTo("{bcrypt}old");
    }

    @Test
    void newPasswordReplacesTheOldHash() throws Exception {
        update(engineer.getId(), "{\"password\": \"password-2\"}").andExpect(status().isOk());

        assertThat(passwordEncoder.matches("password-2", engineer.getPasswordHash())).isTrue();
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
        "{\"fullName\": \"  \"}", "{\"fullName\": \"a\\u0000\"}", "{\"password\": \"short\"}",
        "{\"password\": \"\"}", "{\"role\": \"ROOT\"}", "{\"active\": \"maybe\"}"
    })
    void invalidUpdateIsBadRequest(String json) throws Exception {
        update(engineer.getId(), json).andExpect(status().isBadRequest());
    }

    @Test
    void updateOfMissingUserIsNotFound() throws Exception {
        update(Long.MAX_VALUE, "{\"active\": false}").andExpect(status().isNotFound());
    }

    @Test
    void listIsPagedInFixedOrder() throws Exception {
        asAdmin(get(USERS).param("size", "1").param("page", "1").param("sort", "passwordHash,desc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].email").value("engineer@example.com"))
                .andExpect(jsonPath("$.page.totalElements").value(2))
                .andExpect(content().string(not(containsString("bcrypt"))));
    }

    @Test
    void hugePageNumberIsBadRequest() throws Exception {
        for (String list : List.of(USERS, "/api/v1/assets", "/api/v1/vulnerabilities", "/api/v1/findings")) {
            asAdmin(get(list).param("page", "2147483647")).andExpect(status().isBadRequest());
        }
    }

    @Test
    void optionsShowOnlyActiveUsersToAnalyst() throws Exception {
        AppUser analyst = userRepository.save(new AppUser("analyst@example.com", "Анна", "hash", Role.ANALYST));
        engineer.update(engineer.getFullName(), engineer.getRole(), false);

        mvc.perform(get(USERS + "/options").with(user(new AppUserDetails(analyst))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].fullName", hasItem("Анна")))
                .andExpect(jsonPath("$[*].fullName", not(hasItem("Елена Engineer"))))
                .andExpect(jsonPath("$[0].email").doesNotExist());
    }

    @Test
    void changesAreRecordedInTheAuditWithoutThePassword() throws Exception {
        update(engineer.getId(), "{\"role\": \"ANALYST\", \"active\": false, \"password\": \"password-2\"}")
                .andExpect(status().isOk());

        Map<String, Object> record = lastAudit();
        assertThat(record).containsEntry("actor_id", admin.getId())
                .containsEntry("action", "UPDATE")
                .containsEntry("entity_type", "USER")
                .containsEntry("entity_id", engineer.getId())
                .containsEntry("details",
                        "engineer@example.com: роля: ENGINEER → ANALYST; активен: да → не; нова парола");
    }

    @Test
    void createdUserIsRecordedInTheAudit() throws Exception {
        create("new@example.com", "Нов", "ENGINEER", "password-1").andExpect(status().isCreated());

        assertThat(lastAudit()).containsEntry("action", "CREATE").containsEntry("details", "new@example.com, ENGINEER");
    }

    @Test
    void updateWithoutChangeLeavesNoRecord() throws Exception {
        int before = jdbc.queryForObject("SELECT count(*) FROM audit_log", Integer.class);

        update(engineer.getId(), "{\"role\": \"ENGINEER\"}").andExpect(status().isOk());

        assertThat(jdbc.queryForObject("SELECT count(*) FROM audit_log", Integer.class)).isEqualTo(before);
    }

    private ResultActions create(String email, String fullName, String role, String password) throws Exception {
        return send(post(USERS), "{\"email\": \"%s\", \"fullName\": \"%s\", \"role\": \"%s\", \"password\": \"%s\"}"
                .formatted(email, fullName, role, password));
    }

    private ResultActions update(Long id, String json) throws Exception {
        return send(patch(USERS + "/{id}", id), json);
    }

    private ResultActions send(MockHttpServletRequestBuilder request, String json) throws Exception {
        return asAdmin(request.contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private ResultActions asAdmin(MockHttpServletRequestBuilder request) throws Exception {
        return mvc.perform(request.with(user(new AppUserDetails(admin))).with(csrfToken()));
    }

    private Map<String, Object> lastAudit() {
        return jdbc.queryForMap("SELECT * FROM audit_log ORDER BY id DESC LIMIT 1");
    }
}
