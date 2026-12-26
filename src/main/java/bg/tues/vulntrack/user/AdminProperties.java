package bg.tues.vulntrack.user;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/** Login details of the first ADMIN. The application does not start without them. */
@Validated
@ConfigurationProperties("vulntrack.admin")
public record AdminProperties(
        @NotBlank @Email @Size(max = 100) String email,
        @NotBlank String password) {
}
