package bg.tues.vulntrack.audit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import bg.tues.vulntrack.common.DomainEvent;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class AuditLogListenerTest {

    private static final Instant NOW = Instant.parse("2026-01-15T10:00:00Z");

    private final AuditLogRepository repository = mock(AuditLogRepository.class);
    private final AuditLogListener listener = new AuditLogListener(repository, Clock.fixed(NOW, ZoneOffset.UTC));

    @Test
    void savesEverythingFromTheEventWithTheCurrentTime() {
        listener.on(new TestEvent(7L, "UPDATE", "ASSET", 42L, "criticality 3 -> 5"));

        ArgumentCaptor<AuditLog> saved = ArgumentCaptor.forClass(AuditLog.class);
        verify(repository).save(saved.capture());
        assertThat(saved.getValue()).usingRecursiveComparison()
                .isEqualTo(new AuditLog(7L, "UPDATE", "ASSET", 42L, "criticality 3 -> 5", NOW));
    }

    private record TestEvent(Long actorId, String action, String entityType, Long entityId, String details)
            implements DomainEvent {
    }
}
