package bg.tues.vulntrack.user;

import jakarta.validation.constraints.AssertTrue;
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

    public AdminProperties {
        email = email == null ? null : AppUser.normalizeEmail(email);
    }

    /** Not a constraint on the password itself, because Spring Boot prints a rejected value in the log. */
    @AssertTrue(message = Passwords.RULE)
    public boolean isPasswordLengthValid() {
        return password == null || password.isBlank() || Passwords.hasValidLength(password);
    }

    /** Without the password, so that it cannot reach the log. */
    @Override
    public String toString() {
        return "AdminProperties[email=" + email + "]";
    }
}
