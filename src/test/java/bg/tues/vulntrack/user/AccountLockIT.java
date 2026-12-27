package bg.tues.vulntrack.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import bg.tues.vulntrack.PostgresIntegrationTest;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.core.AuthenticationException;

/** The count of wrong passwords as it is kept in the database between logins. */
class AccountLockIT extends PostgresIntegrationTest {

    @Autowired
    private AuthService authService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private JdbcTemplate jdbc;

    @BeforeEach
    @AfterEach
    void unlockAdmin() {
        jdbc.update("UPDATE app_user SET failed_login_attempts = 0, locked_until = NULL");
    }

    @Test
    void wrongPasswordIsCountedDespiteTheException() {
        failLogins(1);

        assertThat(admin().getFailedLoginAttempts()).isEqualTo(1);
    }

    @Test
    void afterFiveWrongPasswordsEvenTheRightOneIsRefused() {
        failLogins(5);

        assertThatThrownBy(() -> authService.login(ADMIN_EMAIL, ADMIN_PASSWORD)).isInstanceOf(LockedException.class);
    }

    @Test
    void attemptsDuringTheLockDoNotExtendIt() {
        failLogins(5);
        AppUser locked = admin();

        assertThatThrownBy(() -> authService.login(ADMIN_EMAIL, "wrong")).isInstanceOf(LockedException.class);

        assertThat(admin().getLockedUntil()).isEqualTo(locked.getLockedUntil());
        assertThat(admin().getFailedLoginAttempts()).isEqualTo(5);
    }

    @Test
    void rightPasswordStartsTheCountOver() {
        failLogins(4);

        authService.login(ADMIN_EMAIL, ADMIN_PASSWORD);

        assertThat(admin().getFailedLoginAttempts()).isZero();
    }

    @Test
    void afterTheLockEndsTheRightPasswordWorks() {
        failLogins(5);
        endLock();

        assertThatCode(() -> authService.login(ADMIN_EMAIL, ADMIN_PASSWORD)).doesNotThrowAnyException();
    }

    @Test
    void afterTheLockEndsOneMistakeDoesNotLockAgain() {
        failLogins(5);
        endLock();

        failLogins(1);

        assertThat(admin().getFailedLoginAttempts()).isEqualTo(1);
        assertThat(admin().getLockedUntil()).isNull();
    }

    @Test
    void onlyFivePasswordsAreCheckedWhenManyArriveAtOnce() throws Exception {
        Callable<Class<?>> attempt = () -> {
            try {
                authService.login(ADMIN_EMAIL, "wrong");
                return null;
            } catch (AuthenticationException e) {
                return e.getClass();
            }
        };

        List<Class<?>> refusals;
        try (ExecutorService threads = Executors.newFixedThreadPool(20)) {
            refusals = threads.invokeAll(Stream.generate(() -> attempt).limit(20).toList()).stream()
                    .<Class<?>>map(Future::resultNow).toList();
        }

        assertThat(refusals).filteredOn(BadCredentialsException.class::equals).hasSize(5);
        assertThat(refusals).filteredOn(LockedException.class::equals).hasSize(15);
    }

    private void failLogins(int count) {
        for (int i = 0; i < count; i++) {
            assertThatThrownBy(() -> authService.login(ADMIN_EMAIL, "wrong"))
                    .isInstanceOf(BadCredentialsException.class);
        }
    }

    private void endLock() {
        jdbc.update("UPDATE app_user SET locked_until = now() - interval '1 second'");
    }

    private AppUser admin() {
        return userRepository.findByEmail(ADMIN_EMAIL).orElseThrow();
    }
}
