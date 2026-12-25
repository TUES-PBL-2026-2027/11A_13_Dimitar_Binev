package bg.tues.vulntrack;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(properties = "spring.flyway.enabled=false")
class VulnTrackApplicationTests {

    @Test
    void contextLoads() {
    }
}
