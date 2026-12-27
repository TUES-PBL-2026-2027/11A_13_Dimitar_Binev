package bg.tues.vulntrack.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class ClockConfigTest {

    @Test
    void afterMidnightInSofiaItIsAlreadyTheNextDay() {
        Clock clock = new ClockConfig().clock();
        Clock halfPastMidnight = Clock.fixed(Instant.parse("2026-01-14T22:30:00Z"), clock.getZone());

        assertThat(LocalDate.now(halfPastMidnight)).isEqualTo(LocalDate.of(2026, 1, 15));
    }
}
