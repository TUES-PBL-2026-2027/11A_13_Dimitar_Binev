package bg.tues.vulntrack.config;

import java.time.Clock;
import java.time.ZoneId;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** The current time comes from a bean, so that tests can replace it with a fixed one. */
@Configuration
public class ClockConfig {

    /** Moments are the same everywhere, but "today" depends on the time zone, and the users are in Bulgaria. */
    private static final ZoneId ZONE = ZoneId.of("Europe/Sofia");

    @Bean
    public Clock clock() {
        return Clock.system(ZONE);
    }
}
