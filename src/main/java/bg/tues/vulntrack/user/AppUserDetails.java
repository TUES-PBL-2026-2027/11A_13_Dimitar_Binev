package bg.tues.vulntrack.user;

import bg.tues.vulntrack.common.Role;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.userdetails.User;

/**
 * The logged-in user as Spring Security sees it. It is kept in the session, so it holds only what
 * each request needs; Spring Security removes the password hash after login. A locked account is refused
 * earlier, in {@link LoginAttempts}.
 */
public class AppUserDetails extends User {

    private static final long serialVersionUID = 1L;

    private final Long id;
    private final Role role;

    public AppUserDetails(AppUser user) {
        super(user.getEmail(), user.getPasswordHash(), user.isActive(), true, true, true,
                AuthorityUtils.createAuthorityList("ROLE_" + user.getRole().name()));
        this.id = user.getId();
        this.role = user.getRole();
    }

    public Long getId() {
        return id;
    }

    public Role getRole() {
        return role;
    }
}
