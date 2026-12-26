package bg.tues.vulntrack.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import bg.tues.vulntrack.PostgresIntegrationTest;
import com.jayway.jsonpath.JsonPath;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

class AuthControllerIT extends PostgresIntegrationTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private JdbcTemplate jdbc;

    @AfterEach
    void restoreDatabase() {
        jdbc.update("DELETE FROM spring_session");
        jdbc.update("UPDATE app_user SET active = true WHERE email = ?", ADMIN_EMAIL);
    }

    @Test
    void loginReturnsTheUserWithoutThePasswordHash() throws Exception {
        login(ADMIN_EMAIL, ADMIN_PASSWORD)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(ADMIN_EMAIL))
                .andExpect(jsonPath("$.role").value("ADMIN"))
                .andExpect(content().string(not(containsString("bcrypt"))));
    }

    @Test
    void loginIgnoresTheCaseOfTheEmail() throws Exception {
        login(ADMIN_EMAIL.toUpperCase(), ADMIN_PASSWORD).andExpect(status().isOk());
    }

    @ParameterizedTest
    @CsvSource({
        "admin@example.com,   wrong-password",
        "missing@example.com, test-admin"
    })
    void refusedLoginDoesNotSayWhy(String email, String password) throws Exception {
        expectRefused(login(email, password));
    }

    @Test
    void deactivatedUserIsRefusedWithTheSameMessage() throws Exception {
        jdbc.update("UPDATE app_user SET active = false WHERE email = ?", ADMIN_EMAIL);

        expectRefused(login(ADMIN_EMAIL, ADMIN_PASSWORD));
    }

    @Test
    void veryLongPasswordIsRefused() throws Exception {
        expectRefused(login(ADMIN_EMAIL, "x".repeat(500)));
    }

    @Test
    void emptyLoginListsTheMissingFields() throws Exception {
        login("", "")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.email").value("Въведете имейл."))
                .andExpect(jsonPath("$.errors.password").value("Въведете парола."));
    }

    @Test
    void nullCharacterInTheEmailIsInvalid() throws Exception {
        login("admin\\u0000@example.com", ADMIN_PASSWORD)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.email").value("Имейлът съдържа непозволени знаци."));
    }

    @Test
    void loginReplacesTheCsrfToken() throws Exception {
        Cookie token = login(ADMIN_EMAIL, ADMIN_PASSWORD).andReturn().getResponse().getCookie("XSRF-TOKEN");

        assertThat(token.getValue()).isNotBlank().isNotEqualTo("test-token");
    }

    @Test
    void meReturnsTheLoggedInUser() throws Exception {
        mvc.perform(get("/api/v1/auth/me").cookie(loggedInCookie()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(ADMIN_EMAIL));
    }

    @Test
    void secondLoginChangesTheSessionId() throws Exception {
        Cookie before = loggedInCookie();

        Cookie after = mvc.perform(loginRequest(ADMIN_EMAIL, ADMIN_PASSWORD).cookie(before).with(csrfToken()))
                .andReturn().getResponse().getCookie("SESSION");

        assertThat(after.getValue()).isNotEqualTo(before.getValue());
        mvc.perform(get("/api/v1/auth/me").cookie(before)).andExpect(status().isUnauthorized());
    }

    @Test
    void logoutEndsTheSession() throws Exception {
        Cookie session = loggedInCookie();

        mvc.perform(post("/api/v1/auth/logout").cookie(session).with(csrfToken())).andExpect(status().isNoContent());

        mvc.perform(get("/api/v1/auth/me").cookie(session)).andExpect(status().isUnauthorized());
        assertThat(jdbc.queryForObject("SELECT count(*) FROM spring_session", Integer.class)).isZero();
    }

    @Test
    void csrfTokenFromTheAddressIsAccepted() throws Exception {
        var response = mvc.perform(get("/api/v1/auth/csrf")).andExpect(status().isOk()).andReturn().getResponse();
        String header = JsonPath.read(response.getContentAsString(), "$.headerName");
        String token = JsonPath.read(response.getContentAsString(), "$.token");

        mvc.perform(loginRequest(ADMIN_EMAIL, ADMIN_PASSWORD)
                        .cookie(response.getCookie("XSRF-TOKEN"))
                        .header(header, token))
                .andExpect(status().isOk());
    }

    private Cookie loggedInCookie() throws Exception {
        return login(ADMIN_EMAIL, ADMIN_PASSWORD).andExpect(status().isOk())
                .andReturn().getResponse().getCookie("SESSION");
    }

    private ResultActions login(String email, String password) throws Exception {
        return mvc.perform(loginRequest(email, password).with(csrfToken()));
    }

    private static MockHttpServletRequestBuilder loginRequest(
            String email, String password) {
        return post("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\": \"%s\", \"password\": \"%s\"}".formatted(email, password));
    }

    private static void expectRefused(ResultActions result) throws Exception {
        result.andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value("Грешен имейл или парола."));
    }
}
