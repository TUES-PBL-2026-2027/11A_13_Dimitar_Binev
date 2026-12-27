package bg.tues.vulntrack.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import bg.tues.vulntrack.PostgresIntegrationTest;
import bg.tues.vulntrack.common.Role;
import bg.tues.vulntrack.user.AppUser;
import bg.tues.vulntrack.user.AppUserDetails;
import jakarta.servlet.http.Cookie;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;

/** The access table from section 3.3 of the Phase 1 document. */
class AccessRulesIT extends PostgresIntegrationTest {

    @Autowired
    private MockMvc mvc;

    @ParameterizedTest
    @CsvSource({
        // method, address,                    ADMIN, ANALYST, ENGINEER
        "GET,    /api/v1/auth/me,              true,  true,    true",
        "POST,   /api/v1/auth/logout,          true,  true,    true",
        "GET,    /api/v1/users,                true,  false,   false",
        "POST,   /api/v1/users,                true,  false,   false",
        "PATCH,  /api/v1/users/0,              true,  false,   false",
        "GET,    /api/v1/users/options,        true,  true,    false",
        "GET,    /api/v1/assets,               true,  true,    false",
        "POST,   /api/v1/assets,               true,  true,    false",
        "GET,    /api/v1/assets/0,             true,  true,    false",
        "PUT,    /api/v1/assets/0,             true,  true,    false",
        "DELETE, /api/v1/assets/0,             true,  true,    false",
        "GET,    /api/v1/vulnerabilities,      true,  true,    false",
        "POST,   /api/v1/vulnerabilities,      true,  true,    false",
        "POST,   /api/v1/assets/0/findings,    true,  true,    false",
        "GET,    /api/v1/findings,             true,  true,    false",
        "POST,   /api/v1/findings/0/tasks,     true,  true,    false",
        "GET,    /api/v1/tasks,                true,  true,    false",
        "GET,    /api/v1/tasks/mine,           false, false,   true",
        "GET,    /api/v1/tasks/0,              true,  true,    true",
        "POST,   /api/v1/tasks/0/transitions,  true,  true,    true",
        "POST,   /api/v1/tasks/0/undo,         true,  true,    true",
        "GET,    /api/v1/tasks/0/history,      true,  true,    true",
        "GET,    /api/v1/reports/dashboard,    true,  false,   false",
        "GET,    /api/v1/audit-log,            true,  false,   false",
        "GET,    /api/v1/not-listed,           false, false,   false",
        "GET,    /actuator/env,                false, false,   false"
    })
    void eachRoleReachesOnlyItsAddresses(
            HttpMethod method, String address, boolean admin, boolean analyst, boolean engineer) throws Exception {
        assertThat(isAllowed(method, address, Role.ADMIN)).as("ADMIN").isEqualTo(admin);
        assertThat(isAllowed(method, address, Role.ANALYST)).as("ANALYST").isEqualTo(analyst);
        assertThat(isAllowed(method, address, Role.ENGINEER)).as("ENGINEER").isEqualTo(engineer);
        mvc.perform(request(method, address).with(csrfToken())).andExpect(status().isUnauthorized());
    }

    @Test
    void healthIsOpen() throws Exception {
        mvc.perform(get("/actuator/health")).andExpect(status().isOk());
        mvc.perform(get("/actuator/health/readiness")).andExpect(status().isOk());
    }

    @Test
    void requestWithoutLoginGets401InTheCommonFormat() throws Exception {
        mvc.perform(get("/api/v1/assets"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.detail").value("Необходим е вход в системата."));
    }

    @Test
    void requestWithoutCsrfTokenGets403InTheCommonFormat() throws Exception {
        mvc.perform(post("/api/v1/assets").with(user(loggedIn(Role.ANALYST))))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.detail").value("Липсва валиден CSRF токен. Презаредете страницата."));
    }

    @Test
    void requestWithTheWrongRoleGets403InTheCommonFormat() throws Exception {
        mvc.perform(get("/api/v1/users").with(user(loggedIn(Role.ANALYST))))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.detail").value("Нямате право на тази операция."));
    }

    @Test
    void loginWithoutCsrfTokenGets403() throws Exception {
        mvc.perform(post("/api/v1/auth/login")).andExpect(status().isForbidden());
    }

    @Test
    void wrongCsrfTokenGets403() throws Exception {
        mvc.perform(post("/api/v1/assets").with(user(loggedIn(Role.ANALYST)))
                        .cookie(new Cookie("XSRF-TOKEN", "right"))
                        .header("X-XSRF-TOKEN", "wrong"))
                .andExpect(status().isForbidden());
    }

    private boolean isAllowed(HttpMethod method, String address, Role role) throws Exception {
        int status = mvc.perform(request(method, address).with(csrfToken()).with(user(loggedIn(role))))
                .andReturn().getResponse().getStatus();
        assertThat(status).isNotEqualTo(401);
        return status != 403;
    }

    /** A user who is not in the database: here only the role matters. */
    private static AppUserDetails loggedIn(Role role) {
        AppUser user = new AppUser("user@example.com", "User", "hash", role);
        ReflectionTestUtils.setField(user, "id", 0L);
        return new AppUserDetails(user, Instant.now());
    }
}
