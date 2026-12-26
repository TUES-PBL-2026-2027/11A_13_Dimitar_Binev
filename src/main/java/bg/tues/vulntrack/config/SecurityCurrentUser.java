package bg.tues.vulntrack.config;

import bg.tues.vulntrack.common.CurrentUser;
import bg.tues.vulntrack.common.Role;
import bg.tues.vulntrack.user.AppUserDetails;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

/** Takes the logged-in user from Spring Security. */
@Component
public class SecurityCurrentUser implements CurrentUser {

    @Override
    public Long id() {
        return details().getId();
    }

    @Override
    public Role role() {
        return details().getRole();
    }

    private static AppUserDetails details() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getPrincipal() instanceof AppUserDetails details) {
            return details;
        }
        throw new IllegalStateException("No logged-in user");
    }
}
