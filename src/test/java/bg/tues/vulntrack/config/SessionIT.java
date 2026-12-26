package bg.tues.vulntrack.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import bg.tues.vulntrack.PostgresIntegrationTest;
import bg.tues.vulntrack.user.AppUserDetailsService;
import jakarta.servlet.http.Cookie;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextImpl;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.session.FindByIndexNameSessionRepository;
import org.springframework.session.Session;
import org.springframework.test.web.servlet.MockMvc;

/** Sessions live in PostgreSQL, so every copy of the application sees them. */
class SessionIT extends PostgresIntegrationTest {

    private static final String ADMIN_ONLY = "/api/v1/audit-log";

    @Autowired
    private MockMvc mvc;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private FindByIndexNameSessionRepository<? extends Session> sessions;

    @Autowired
    private AppUserDetailsService userDetailsService;

    @BeforeEach
    void deleteSessions() {
        jdbc.update("DELETE FROM spring_session");
    }

    @Test
    void sessionIsStoredWithTheEmailAndEightHourLimit() {
        saveAdminSession(sessions, Instant.now());

        Map<String, Object> row = jdbc.queryForMap("SELECT * FROM spring_session");

        assertThat(row).containsEntry("principal_name", ADMIN_EMAIL)
                .containsEntry("max_inactive_interval", (int) Duration.ofHours(8).toSeconds());
        assertThat(sessions.findByPrincipalName(ADMIN_EMAIL)).hasSize(1);
    }

    @Test
    void userAndRoleAreReadFromTheStoredSession() throws Exception {
        Cookie cookie = saveAdminSession(sessions, Instant.now());

        int status = mvc.perform(get(ADMIN_ONLY).cookie(cookie)).andReturn().getResponse().getStatus();

        assertThat(status).isNotIn(401, 403);
    }

    @Test
    void sessionUnusedForMoreThanEightHoursGets401() throws Exception {
        Cookie cookie = saveAdminSession(sessions, Instant.now().minus(Duration.ofHours(8).plusMinutes(1)));

        mvc.perform(get(ADMIN_ONLY).cookie(cookie)).andExpect(status().isUnauthorized());
    }

    @Test
    void deletedSessionGets401() throws Exception {
        Cookie cookie = saveAdminSession(sessions, Instant.now());
        deleteSessions();

        mvc.perform(get(ADMIN_ONLY).cookie(cookie)).andExpect(status().isUnauthorized());
    }

    @Test
    void requestWithoutLoginLeavesNoSession() throws Exception {
        mvc.perform(get(ADMIN_ONLY)).andExpect(status().isUnauthorized());

        assertThat(jdbc.queryForObject("SELECT count(*) FROM spring_session", Integer.class)).isZero();
    }

    private <S extends Session> Cookie saveAdminSession(
            FindByIndexNameSessionRepository<S> repository, Instant lastUsed) {
        UserDetails admin = userDetailsService.loadUserByUsername(ADMIN_EMAIL);
        S session = repository.createSession();
        session.setAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY,
                new SecurityContextImpl(UsernamePasswordAuthenticationToken.authenticated(
                        admin, null, admin.getAuthorities())));
        session.setLastAccessedTime(lastUsed);
        repository.save(session);
        return new Cookie("SESSION",
                Base64.getEncoder().encodeToString(session.getId().getBytes(StandardCharsets.UTF_8)));
    }
}
