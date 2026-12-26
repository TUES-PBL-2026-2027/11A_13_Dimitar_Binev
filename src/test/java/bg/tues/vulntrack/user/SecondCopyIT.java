package bg.tues.vulntrack.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import bg.tues.vulntrack.PostgresIntegrationTest;
import bg.tues.vulntrack.VulnTrackApplication;
import jakarta.servlet.http.Cookie;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Two copies of the application on one database, as in Kubernetes. The second copy is a real server,
 * and it also stands for the same application after a restart.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class SecondCopyIT extends PostgresIntegrationTest {

    @Autowired
    private MockMvc firstCopy;

    @Autowired
    private JdbcTemplate jdbc;

    private final HttpClient client = HttpClient.newHttpClient();
    private ConfigurableApplicationContext secondCopy;

    @BeforeAll
    void startSecondCopy(@Autowired Environment environment) {
        String[] settings = Stream.of("DB_HOST", "DB_PORT", "DB_NAME", "DB_OWNER_USER", "DB_OWNER_PASSWORD",
                        "DB_APP_USER", "DB_APP_PASSWORD", "ADMIN_EMAIL", "ADMIN_PASSWORD")
                .map(name -> "--" + name + "=" + environment.getProperty(name))
                .toArray(String[]::new);
        secondCopy = new SpringApplicationBuilder(VulnTrackApplication.class)
                .properties("server.port=0").run(settings);
    }

    @AfterAll
    void stopSecondCopy() {
        secondCopy.close();
        client.close();
        jdbc.update("DELETE FROM spring_session");
    }

    @Test
    void loginInOneCopyIsValidInTheOther() throws Exception {
        String sessionId = sessionCookie(loginToSecondCopy()).split("[=;]")[1];

        firstCopy.perform(get("/api/v1/auth/me").cookie(new Cookie("SESSION", sessionId)))
                .andExpect(status().isOk());
    }

    @Test
    void sessionCookieIsProtected() throws Exception {
        assertThat(sessionCookie(loginToSecondCopy()))
                .contains("HttpOnly").contains("Secure").contains("SameSite=Strict");
    }

    private HttpResponse<String> loginToSecondCopy() throws Exception {
        String port = secondCopy.getEnvironment().getProperty("local.server.port");
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/v1/auth/login"))
                .header("Content-Type", "application/json")
                .header("Cookie", "XSRF-TOKEN=test-token")
                .header("X-XSRF-TOKEN", "test-token")
                .POST(HttpRequest.BodyPublishers.ofString(
                        "{\"email\": \"%s\", \"password\": \"%s\"}".formatted(ADMIN_EMAIL, ADMIN_PASSWORD)))
                .build();
        HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
        assertThat(response.statusCode()).isEqualTo(200);
        return response;
    }

    private static String sessionCookie(HttpResponse<String> response) {
        return response.headers().allValues("Set-Cookie").stream()
                .filter(cookie -> cookie.startsWith("SESSION=")).findFirst().orElseThrow();
    }
}
