package bg.tues.vulntrack.user;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class PasswordSafetyTest {

    @Test
    void passwordIsNotInTheTextForTheLog() {
        assertThat(new LoginRequest("user@example.com", "secret")).asString().doesNotContain("secret");
        assertThat(new AdminProperties("user@example.com", "secret")).asString().doesNotContain("secret");
    }

    @ParameterizedTest
    @CsvSource({"a, 7, false", "a, 8, true", "a, 72, true", "a, 73, false", "я, 36, true", "я, 37, false"})
    void passwordIsLimitedByBytesAndNotByLetters(String letter, int count, boolean valid) {
        AdminProperties admin = new AdminProperties("user@example.com", letter.repeat(count));

        assertThat(admin.isPasswordLengthValid()).isEqualTo(valid);
    }
}
