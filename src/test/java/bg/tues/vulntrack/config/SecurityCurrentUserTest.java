package bg.tues.vulntrack.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;

import bg.tues.vulntrack.common.CurrentUser;
import bg.tues.vulntrack.common.Role;
import bg.tues.vulntrack.user.AppUser;
import bg.tues.vulntrack.user.AppUserDetails;
import java.time.Instant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.util.ReflectionTestUtils;

class SecurityCurrentUserTest {

    private final CurrentUser currentUser = new SecurityCurrentUser();

    @AfterEach
    void logOut() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void returnsIdAndRoleOfTheLoggedInUser() {
        AppUser user = new AppUser("user@example.com", "User", "hash", Role.ENGINEER);
        ReflectionTestUtils.setField(user, "id", 7L);
        AppUserDetails details = new AppUserDetails(user, Instant.now());
        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated(details, null, details.getAuthorities()));

        assertThat(currentUser.id()).isEqualTo(7L);
        assertThat(currentUser.role()).isEqualTo(Role.ENGINEER);
    }

    @Test
    void failsWithoutLogin() {
        assertThatIllegalStateException().isThrownBy(currentUser::id);
    }
}
