package bg.tues.vulntrack.user;

import static org.assertj.core.api.Assertions.assertThat;

import bg.tues.vulntrack.PostgresIntegrationTest;
import bg.tues.vulntrack.common.Role;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;

/** The application has already started once, so the first ADMIN exists before every test. */
@Transactional
class AdminInitializerIT extends PostgresIntegrationTest {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Test
    void startupCreatesActiveAdmin() {
        AppUser admin = findAdmin();

        assertThat(admin.getRole()).isEqualTo(Role.ADMIN);
        assertThat(admin.isActive()).isTrue();
        assertThat(admin.getFailedLoginAttempts()).isZero();
        assertThat(admin.getLockedUntil()).isNull();
    }

    @Test
    void passwordIsStoredAsBcryptHash() {
        String hash = findAdmin().getPasswordHash();

        assertThat(hash).startsWith("{bcrypt}$2").doesNotContain(ADMIN_PASSWORD);
        assertThat(passwordEncoder.matches(ADMIN_PASSWORD, hash)).isTrue();
    }

    @Test
    void secondStartKeepsTheExistingAdmin() {
        String hashBefore = findAdmin().getPasswordHash();
        long usersBefore = userRepository.count();
        AdminProperties changed = new AdminProperties(ADMIN_EMAIL.toUpperCase(), "another-password");

        new AdminInitializer(changed, userRepository, passwordEncoder).run(new DefaultApplicationArguments());

        assertThat(userRepository.count()).isEqualTo(usersBefore);
        assertThat(findAdmin().getPasswordHash()).isEqualTo(hashBefore);
    }

    @Test
    void insertIsSkippedWhenAnotherCopyWasFaster() {
        AppUser sameEmail = new AppUser(ADMIN_EMAIL, "Second", "hash", Role.ADMIN);

        assertThat(userRepository.insertIfAbsent(sameEmail)).isZero();
    }

    private AppUser findAdmin() {
        return userRepository.findByEmail(ADMIN_EMAIL).orElseThrow();
    }
}
