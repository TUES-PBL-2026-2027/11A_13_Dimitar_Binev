package bg.tues.vulntrack.user;

import bg.tues.vulntrack.common.Role;
import bg.tues.vulntrack.common.Texts;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record CreateUserRequest(
        @NotBlank(message = "Въведете имейл.")
        @Email(message = "Имейлът не е валиден.")
        @Size(max = 100, message = "Имейлът е до 100 знака.")
        @Pattern(regexp = "\\P{Cntrl}*", message = "Имейлът съдържа непозволени знаци.")
        String email,

        @NotBlank(message = "Въведете име.")
        @Size(max = 100, message = "Името е до 100 знака.")
        @Pattern(regexp = "\\P{Cntrl}*", message = "Името съдържа непозволени знаци.")
        String fullName,

        @NotNull(message = "Изберете роля.")
        Role role,

        @NotBlank(message = "Въведете парола.")
        String password) {

    public CreateUserRequest {
        email = email == null ? null : AppUser.normalizeEmail(email);
        fullName = Texts.strip(fullName);
    }

    /** Without the password, so that it cannot reach the log. */
    @Override
    public String toString() {
        return "CreateUserRequest[email=" + email + ", fullName=" + fullName + ", role=" + role + "]";
    }
}
