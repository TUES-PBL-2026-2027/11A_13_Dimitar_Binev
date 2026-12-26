package bg.tues.vulntrack.user;

import bg.tues.vulntrack.common.Role;

/** A user as the API shows it, without the password hash. */
public record UserResponse(Long id, String email, String fullName, Role role, boolean active) {

    static UserResponse from(AppUser user) {
        return new UserResponse(
                user.getId(), user.getEmail(), user.getFullName(), user.getRole(), user.isActive());
    }
}
