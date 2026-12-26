package bg.tues.vulntrack.user;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record LoginRequest(
        @NotBlank(message = "Въведете имейл.")
        @Size(max = 100, message = "Имейлът е до 100 знака.")
        @Pattern(regexp = "\\P{Cntrl}*", message = "Имейлът съдържа непозволени знаци.")
        String email,

        @NotBlank(message = "Въведете парола.")
        String password) {

    /** Without the password: Spring logs request bodies at DEBUG level. */
    @Override
    public String toString() {
        return "LoginRequest[email=" + email + "]";
    }
}
