package bg.tues.vulntrack.user;

import bg.tues.vulntrack.common.Role;
import bg.tues.vulntrack.common.Texts;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Only the fields that are sent are changed. The email is the login name and stays the same. */
public record UpdateUserRequest(
        @Size(max = 100, message = "Името е до 100 знака.")
        @Pattern(regexp = "\\P{Cntrl}*[^\\p{Cntrl}\\s]\\P{Cntrl}*", message = "Името е празно или с непозволени знаци.")
        String fullName,

        Role role,

        Boolean active,

        String password) {

    public UpdateUserRequest {
        fullName = Texts.strip(fullName);
    }

    /** Without the password, so that it cannot reach the log. */
    @Override
    public String toString() {
        return "UpdateUserRequest[fullName=" + fullName + ", role=" + role + ", active=" + active + "]";
    }
}
