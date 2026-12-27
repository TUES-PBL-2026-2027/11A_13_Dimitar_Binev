package bg.tues.vulntrack.user;

import static org.assertj.core.api.Assertions.assertThat;

import bg.tues.vulntrack.PostgresIntegrationTest;
import bg.tues.vulntrack.common.ConflictException;
import bg.tues.vulntrack.common.Role;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

/** Two requests at the same moment remove the two only admins. One of them has to fail. */
class LastAdminRaceIT extends PostgresIntegrationTest {

    @Autowired
    private UserService userService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private JdbcTemplate jdbc;

    private AppUser first;
    private AppUser second;

    @BeforeEach
    void addSecondAdmin() {
        first = userRepository.findByEmail(ADMIN_EMAIL).orElseThrow();
        second = userRepository.save(new AppUser("second@example.com", "Втори", "hash", Role.ADMIN));
    }

    @AfterEach
    void restoreAdmins() {
        jdbc.update("UPDATE app_user SET role = 'ADMIN', active = true WHERE id = ?", first.getId());
        jdbc.update("DELETE FROM app_user WHERE id = ?", second.getId());
    }

    @RepeatedTest(5)
    void oneAdminAlwaysRemains() throws Exception {
        CyclicBarrier together = new CyclicBarrier(2);
        List<Future<Boolean>> results;
        try (ExecutorService threads = Executors.newFixedThreadPool(2)) {
            results = threads.invokeAll(List.of(
                    removal(together, first, new UpdateUserRequest(null, Role.ANALYST, null, null)),
                    removal(together, second, new UpdateUserRequest(null, null, false, null))));
        }

        assertThat(results).extracting(Future::get).containsExactlyInAnyOrder(true, false);
        assertThat(userRepository.countByRoleAndActiveTrue(Role.ADMIN)).isEqualTo(1);
    }

    /** Returns whether the change was accepted. Any other error fails the test. */
    private Callable<Boolean> removal(CyclicBarrier together, AppUser target, UpdateUserRequest request) {
        return () -> {
            AppUserDetails actor = new AppUserDetails(first, Instant.now());
            SecurityContextHolder.getContext().setAuthentication(
                    UsernamePasswordAuthenticationToken.authenticated(actor, null, actor.getAuthorities()));
            together.await();
            try {
                userService.update(target.getId(), request);
                return true;
            } catch (ConflictException e) {
                return false;
            }
        };
    }
}
