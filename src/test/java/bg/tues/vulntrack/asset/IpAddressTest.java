package bg.tues.vulntrack.asset;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

class IpAddressTest {

    private final IpAddress.Validator validator = new IpAddress.Validator();

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", " ", "10.0.0.1", "255.255.255.255", "::1", "2001:db8::1", "::ffff:10.0.0.1"})
    void accepts(String text) {
        assertThat(validator.isValid(text, null)).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "999.1.1.1", "10.0.0", "10", "10.0.0.1.5", "10.0.0.1/24", " 10.0.0.1", "server-1", "localhost",
        "2001:db8::1::2", "12345::", "fe80::1%eth0", ":", "10.0.0.1:80"
    })
    void rejects(String text) {
        assertThat(validator.isValid(text, null)).isFalse();
    }
}
