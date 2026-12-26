package bg.tues.vulntrack.user;

import static org.assertj.core.api.Assertions.assertThat;

import bg.tues.vulntrack.PostgresIntegrationTest;
import bg.tues.vulntrack.common.Role;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Transactional;

@Transactional
class UserRepositoryIT extends PostgresIntegrationTest {

    @Autowired
    private UserRepository userRepository;

    @Test
    void savedUserGetsIdDatesAndLowerCaseEmail() {
        AppUser user = userRepository.saveAndFlush(
                new AppUser("Ivan@Example.com", "Ivan Ivanov", "hash", Role.ENGINEER));

        assertThat(user.getId()).isNotNull();
        assertThat(user.getCreatedAt()).isNotNull().isEqualTo(user.getUpdatedAt());
        assertThat(userRepository.findByEmail("ivan@example.com")).contains(user);
    }
}
