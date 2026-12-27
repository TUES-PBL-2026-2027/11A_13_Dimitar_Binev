package bg.tues.vulntrack.user;

import static org.assertj.core.api.Assertions.assertThat;

import bg.tues.vulntrack.common.Role;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Test;

class AppUserLockTest {

    private static final Instant NOW = Instant.parse("2026-01-15T10:00:00Z");

    private final AppUser user = new AppUser("user@example.com", "User", "hash", Role.ANALYST);

    @Test
    void fourWrongPasswordsDoNotLock() {
        failLogins(4);

        assertThat(user.isLocked(NOW)).isFalse();
        assertThat(user.getFailedLoginAttempts()).isEqualTo(4);
    }

    @Test
    void fifthWrongPasswordLocksForExactlyFifteenMinutes() {
        failLogins(5);

        Instant end = NOW.plus(Duration.ofMinutes(15));
        assertThat(user.isLocked(NOW)).isTrue();
        assertThat(user.isLocked(end.minusNanos(1))).isTrue();
        assertThat(user.isLocked(end)).isFalse();
    }

    @Test
    void resetRemovesTheLockAndTheCount() {
        failLogins(5);

        user.resetFailedLogins();

        assertThat(user.isLocked(NOW)).isFalse();
        assertThat(user.getFailedLoginAttempts()).isZero();
    }

    private void failLogins(int count) {
        for (int i = 0; i < count; i++) {
            user.registerFailedLogin(NOW);
        }
    }
}
