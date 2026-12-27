package bg.tues.vulntrack.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import bg.tues.vulntrack.PostgresIntegrationTest;
import bg.tues.vulntrack.TestSessions;
import bg.tues.vulntrack.common.Role;
import jakarta.servlet.http.Cookie;
import java.time.Instant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.session.FindByIndexNameSessionRepository;
import org.springframework.session.Session;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

/** What happens to open sessions and to the last ADMIN when a user is changed. Rolled back after each test. */
@Transactional
class UserAccessChangeIT extends PostgresIntegrationTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private FindByIndexNameSessionRepository<? extends Session> sessions;

    private AppUser admin;
    private AppUser analyst;

    @BeforeEach
    void addAnalyst() {
        admin = userRepository.findByEmail(ADMIN_EMAIL).orElseThrow();
        analyst = userRepository.saveAndFlush(new AppUser("analyst@example.com", "Анна", "hash", Role.ANALYST));
    }

    /** Sessions are saved in transactions of their own, so the rollback does not remove them. */
    @AfterEach
    void deleteSessions() {
        for (AppUser user : new AppUser[] {admin, analyst}) {
            sessions.findByPrincipalName(user.getEmail()).keySet().forEach(sessions::deleteById);
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"{\"active\": false}", "{\"role\": \"ENGINEER\"}", "{\"password\": \"password-2\"}"})
    void changeOfAccessEndsAllSessionsOfTheUser(String change) throws Exception {
        Cookie laptop = openSession(analyst);
        Cookie phone = openSession(analyst);
        Cookie other = openSession(admin);
        expectLoggedIn(laptop, true);

        update(analyst, change).andExpect(status().isOk());

        expectLoggedIn(laptop, false);
        expectLoggedIn(phone, false);
        expectLoggedIn(other, true);
    }

    @ParameterizedTest
    @ValueSource(strings = {"{\"fullName\": \"Анна Нова\"}", "{\"active\": true, \"role\": \"ANALYST\"}"})
    void otherChangesKeepTheSessions(String change) throws Exception {
        Cookie session = openSession(analyst);

        update(analyst, change).andExpect(status().isOk());

        expectLoggedIn(session, true);
    }

    @ParameterizedTest
    @ValueSource(strings = {"{\"active\": false}", "{\"role\": \"ANALYST\"}"})
    void lastActiveAdminCannotBeRemoved(String change) throws Exception {
        userRepository.save(inactiveAdmin());

        update(admin, change)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail")
                        .value("Последният активен ADMIN не може да бъде деактивиран или понижен."));
    }

    @Test
    void lastAdminCanStillChangeNameAndPassword() throws Exception {
        update(admin, "{\"fullName\": \"Ново име\", \"password\": \"password-2\", \"role\": \"ADMIN\"}")
                .andExpect(status().isOk());
    }

    @Test
    void adminCanBeRemovedWhileAnotherOneIsActive() throws Exception {
        userRepository.save(new AppUser("second@example.com", "Втори", "hash", Role.ADMIN));

        update(admin, "{\"active\": false}").andExpect(status().isOk());

        assertThat(admin.isActive()).isFalse();
    }

    private static AppUser inactiveAdmin() {
        AppUser user = new AppUser("old-admin@example.com", "Стар", "hash", Role.ADMIN);
        user.update(user.getFullName(), user.getRole(), false);
        return user;
    }

    private Cookie openSession(AppUser user) {
        return TestSessions.save(sessions, new AppUserDetails(user, Instant.now()), Instant.now());
    }

    private void expectLoggedIn(Cookie session, boolean expected) throws Exception {
        mvc.perform(get("/api/v1/auth/me").cookie(session)).andExpect(status().is(expected ? 200 : 401));
    }

    private ResultActions update(AppUser target, String json) throws Exception {
        return mvc.perform(patch("/api/v1/users/{id}", target.getId())
                .with(user(new AppUserDetails(admin, Instant.now()))).with(csrfToken())
                .contentType(MediaType.APPLICATION_JSON).content(json));
    }
}
