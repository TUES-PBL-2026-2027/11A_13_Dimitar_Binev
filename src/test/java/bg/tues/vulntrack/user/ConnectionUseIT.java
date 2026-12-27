package bg.tues.vulntrack.user;

import static org.assertj.core.api.Assertions.assertThat;

import bg.tues.vulntrack.PostgresIntegrationTest;
import bg.tues.vulntrack.common.Role;
import com.zaxxer.hikari.HikariDataSource;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

/** Many requests at once must not use up the database connections. */
class ConnectionUseIT extends PostgresIntegrationTest {

    private static final int SLOW_BCRYPT = 13;

    @Autowired
    private AuthService authService;

    @Autowired
    private UserService userService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private HikariDataSource dataSource;

    @Autowired
    private JdbcTemplate jdbc;

    private String adminHash;

    @AfterEach
    void restoreUsers() {
        jdbc.update("DELETE FROM app_user WHERE email LIKE 'many-%'");
        if (adminHash != null) {
            jdbc.update("UPDATE app_user SET password_hash = ? WHERE email = ?", adminHash, ADMIN_EMAIL);
        }
    }

    @Test
    void passwordCheckHoldsNoConnection() throws Exception {
        adminHash = userRepository.findByEmail(ADMIN_EMAIL).orElseThrow().getPasswordHash();
        jdbc.update("UPDATE app_user SET password_hash = ? WHERE email = ?",
                "{bcrypt}" + new BCryptPasswordEncoder(SLOW_BCRYPT).encode(ADMIN_PASSWORD), ADMIN_EMAIL);

        List<Integer> samples = new ArrayList<>();
        try (ExecutorService thread = Executors.newSingleThreadExecutor()) {
            Future<?> login = thread.submit(() -> authService.login(ADMIN_EMAIL, ADMIN_PASSWORD));
            while (!login.isDone()) {
                samples.add(dataSource.getHikariPoolMXBean().getActiveConnections());
                Thread.sleep(Duration.ofMillis(5));
            }
            login.get();
        }

        long withConnection = samples.stream().filter(active -> active > 0).count();
        assertThat(withConnection).isLessThan(samples.size() / 2L);
    }

    @Test
    void manyDeactivationsAtOnceAllFinish() throws Exception {
        List<AppUser> users = userRepository.saveAll(IntStream.range(0, 30)
                .mapToObj(i -> new AppUser("many-" + i + "@example.com", "User", "hash", Role.ANALYST)).toList());
        AppUserDetails admin = new AppUserDetails(userRepository.findByEmail(ADMIN_EMAIL).orElseThrow());
        Stream<Callable<UserResponse>> requests = users.stream().map(user -> () -> {
            SecurityContextHolder.getContext().setAuthentication(
                    UsernamePasswordAuthenticationToken.authenticated(admin, null, admin.getAuthorities()));
            return userService.update(user.getId(), new UpdateUserRequest(null, null, false, null));
        });

        Instant start = Instant.now();
        try (ExecutorService threads = Executors.newFixedThreadPool(users.size())) {
            assertThat(threads.invokeAll(requests.toList())).allSatisfy(result ->
                    assertThat(result.get().active()).isFalse());
        }

        assertThat(Duration.between(start, Instant.now())).isLessThan(Duration.ofSeconds(15));
    }
}
