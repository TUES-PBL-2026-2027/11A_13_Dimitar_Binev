package bg.tues.vulntrack.user;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record LoginRequest(
        @NotBlank(message = "Въведете имейл.") @Size(max = 100, message = "Имейлът е до 100 знака.") String email,
        @NotBlank(message = "Въведете парола.") String password) {
}
