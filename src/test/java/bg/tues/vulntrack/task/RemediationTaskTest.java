package bg.tues.vulntrack.task;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import bg.tues.vulntrack.common.InvalidTransitionException;
import bg.tues.vulntrack.common.Role;
import bg.tues.vulntrack.user.AppUser;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.Set;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.test.util.ReflectionTestUtils;

class RemediationTaskTest {

    /** The arrows of the diagram in section 4.2 of the Phase 1 document. */
    private static final Set<String> ALLOWED = Set.of(
            "OPEN -> IN_PROGRESS", "OPEN -> RISK_ACCEPTED",
            "IN_PROGRESS -> FIXED", "IN_PROGRESS -> RISK_ACCEPTED",
            "FIXED -> VERIFIED", "FIXED -> REOPENED",
            "REOPENED -> IN_PROGRESS");

    static Stream<Arguments> allPairs() {
        return Arrays.stream(TaskStatus.values())
                .flatMap(from -> Arrays.stream(TaskStatus.values()).map(to -> Arguments.of(from, to)));
    }

    @ParameterizedTest(name = "{0} -> {1}")
    @MethodSource("allPairs")
    void onlyTheTransitionsOfTheDiagramAreAllowed(TaskStatus from, TaskStatus to) {
        RemediationTask task = taskIn(from);

        if (ALLOWED.contains(from + " -> " + to)) {
            task.transitionTo(to);
            assertThat(task.getStatus()).isEqualTo(to);
        } else {
            assertThatExceptionOfType(InvalidTransitionException.class).isThrownBy(() -> task.transitionTo(to))
                    .withMessageContaining(from.name()).withMessageContaining(to.name());
            assertThat(task.getStatus()).isEqualTo(from);
        }
    }

    @Test
    void thereAreThirtySixPairs() {
        assertThat(allPairs()).hasSize(36);
    }

    @Test
    void finishedStatusesHaveNoWayOut() {
        assertThat(TaskStatus.values()).filteredOn(from ->
                        Arrays.stream(TaskStatus.values()).noneMatch(from::canTransitionTo))
                .containsExactlyInAnyOrderElementsOf(TaskStatus.FINISHED);
    }

    @Test
    void knowsItsAssignee() {
        AppUser engineer = new AppUser("engineer@example.com", "Engineer", "hash", Role.ENGINEER);
        ReflectionTestUtils.setField(engineer, "id", 7L);
        RemediationTask task = new RemediationTask(null, engineer, null, LocalDate.EPOCH);

        assertThat(task.isAssignedTo(7L)).isTrue();
        assertThat(task.isAssignedTo(8L)).isFalse();
    }

    private static RemediationTask taskIn(TaskStatus status) {
        RemediationTask task = new RemediationTask(null, null, null, LocalDate.EPOCH);
        task.revertTo(status);
        return task;
    }
}
