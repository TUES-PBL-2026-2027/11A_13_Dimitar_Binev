package bg.tues.vulntrack;

import jakarta.servlet.http.Cookie;
import java.util.Arrays;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.MountableFile;

/**
 * Starts the application against a real PostgreSQL 16, set up by the same init script as in Docker Compose.
 * The container is shared by all integration tests and is removed when the test run ends.
 */
@SpringBootTest
@AutoConfigureMockMvc
public abstract class PostgresIntegrationTest {

    protected static final String ADMIN_EMAIL = "admin@example.com";
    protected static final String ADMIN_PASSWORD = "test-admin";

    private static final String DB_NAME = "vulntrack";
    private static final String OWNER_USER = "vulntrack_owner";
    private static final String OWNER_PASSWORD = "test-owner";
    private static final String APP_USER = "vulntrack_app";
    private static final String APP_PASSWORD = "test-app";

    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:16")
            .withEnv("DB_NAME", DB_NAME)
            .withEnv("DB_OWNER_USER", OWNER_USER)
            .withEnv("DB_OWNER_PASSWORD", OWNER_PASSWORD)
            .withEnv("DB_APP_USER", APP_USER)
            .withEnv("DB_APP_PASSWORD", APP_PASSWORD)
            .withCopyFileToContainer(
                    MountableFile.forHostPath("docker/postgres/init.sql"),
                    "/docker-entrypoint-initdb.d/init.sql");

    static {
        POSTGRES.start();
    }

    @DynamicPropertySource
    static void environment(DynamicPropertyRegistry registry) {
        registry.add("DB_HOST", POSTGRES::getHost);
        registry.add("DB_PORT", () -> POSTGRES.getMappedPort(PostgreSQLContainer.POSTGRESQL_PORT));
        registry.add("DB_NAME", () -> DB_NAME);
        registry.add("DB_OWNER_USER", () -> OWNER_USER);
        registry.add("DB_OWNER_PASSWORD", () -> OWNER_PASSWORD);
        registry.add("DB_APP_USER", () -> APP_USER);
        registry.add("DB_APP_PASSWORD", () -> APP_PASSWORD);
        registry.add("ADMIN_EMAIL", () -> ADMIN_EMAIL);
        registry.add("ADMIN_PASSWORD", () -> ADMIN_PASSWORD);
    }

    /**
     * Sends the CSRF token the way the page does: the same value in the cookie and in the header.
     * The csrf() of Spring Security Test is not used, because it replaces the application's token storage.
     */
    protected static RequestPostProcessor csrfToken() {
        return request -> {
            Cookie[] cookies = request.getCookies() == null ? new Cookie[0] : request.getCookies();
            Cookie[] withToken = Arrays.copyOf(cookies, cookies.length + 1);
            withToken[cookies.length] = new Cookie("XSRF-TOKEN", "test-token");
            request.setCookies(withToken);
            request.addHeader("X-XSRF-TOKEN", "test-token");
            return request;
        };
    }
}
