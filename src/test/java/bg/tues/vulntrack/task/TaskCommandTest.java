package bg.tues.vulntrack.task;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import bg.tues.vulntrack.common.InvalidInputException;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

class TaskCommandTest {

    private final RemediationTask task = new RemediationTask(null, null, null, LocalDate.EPOCH);

    @Test
    void changeRemembersTheOldStatusAndCanBeUndone() {
        TaskCommand command = new ChangeStatusCommand(task, TaskStatus.IN_PROGRESS, null);

        command.execute();
        assertThat(task.getStatus()).isEqualTo(TaskStatus.IN_PROGRESS);
        assertThat(command.oldStatus()).isEqualTo(TaskStatus.OPEN);
        assertThat(command.reason()).isNull();

        command.undo();
        assertThat(task.getStatus()).isEqualTo(TaskStatus.OPEN);
    }

    @Test
    void acceptedRiskKeepsItsReasonAndCanBeUndone() {
        TaskCommand command = new AcceptRiskCommand(task, "Сървърът се спира до месец.");

        command.execute();
        assertThat(task.getStatus()).isEqualTo(TaskStatus.RISK_ACCEPTED);
        assertThat(command.reason()).isEqualTo("Сървърът се спира до месец.");

        command.undo();
        assertThat(task.getStatus()).isEqualTo(TaskStatus.OPEN);
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "  \n"})
    void riskCannotBeAcceptedWithoutReason(String reason) {
        assertThatExceptionOfType(InvalidInputException.class)
                .isThrownBy(() -> new AcceptRiskCommand(task, reason));
        assertThat(task.getStatus()).isEqualTo(TaskStatus.OPEN);
    }
}
