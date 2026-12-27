package bg.tues.vulntrack.user;

import bg.tues.vulntrack.common.Role;

/** An active user in a list to choose from: the owner of an asset or the assignee of a task. */
public record UserOption(Long id, String fullName, Role role) {

    static UserOption from(AppUser user) {
        return new UserOption(user.getId(), user.getFullName(), user.getRole());
    }
}
