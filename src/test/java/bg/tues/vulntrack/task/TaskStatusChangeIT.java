package bg.tues.vulntrack.task;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import bg.tues.vulntrack.common.InvalidInputException;
import bg.tues.vulntrack.common.InvalidTransitionException;
import bg.tues.vulntrack.common.NotFoundException;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

/** Every change of a task leaves a record in the history and in the audit. Rolled back after each test. */
@Transactional
class TaskStatusChangeIT extends TaskIntegrationTest {

    @Autowired
    private TaskService taskService;

    @Autowired
    private TaskRepository taskRepository;

    @Autowired
    private JdbcTemplate jdbc;

    private Long taskId;

    @BeforeEach
    void addTask() {
        logIn(analyst);
        taskId = taskService.create(addFinding("9.8").getId(), new CreateTaskRequest(engineer.getId())).id();
    }

    @Test
    void creationIsTheFirstRecord() {
        assertThat(history()).singleElement().satisfies(record -> assertThat(record)
                .containsEntry("old_status", null)
                .containsEntry("new_status", "OPEN")
                .containsEntry("changed_by", analyst.getId()));
        assertThat(lastAudit()).containsEntry("action", "CREATE").containsEntry("entity_type", "TASK")
                .containsEntry("entity_id", taskId);
    }

    @Test
    void wholeLifeCycleIsRecordedInOrder() {
        logIn(engineer);
        change(TaskStatus.IN_PROGRESS, null);
        change(TaskStatus.FIXED, null);
        logIn(analyst);
        change(TaskStatus.REOPENED, null);
        change(TaskStatus.IN_PROGRESS, null);
        change(TaskStatus.FIXED, null);
        assertThat(change(TaskStatus.VERIFIED, null).status()).isEqualTo(TaskStatus.VERIFIED);

        assertThat(history()).extracting(record -> record.get("old_status") + " " + record.get("new_status"))
                .containsExactly("null OPEN", "OPEN IN_PROGRESS", "IN_PROGRESS FIXED", "FIXED REOPENED",
                        "REOPENED IN_PROGRESS", "IN_PROGRESS FIXED", "FIXED VERIFIED");
        assertThat(history().get(1)).containsEntry("changed_by", engineer.getId());
        assertThat(lastAudit()).containsEntry("action", "STATUS_CHANGE").containsEntry("details", "FIXED → VERIFIED")
                .containsEntry("actor_id", analyst.getId());
    }

    @Test
    void acceptedRiskKeepsItsReason() {
        change(TaskStatus.RISK_ACCEPTED, "Няма поправка от производителя.");

        assertThat(history().getLast()).containsEntry("new_status", "RISK_ACCEPTED")
                .containsEntry("reason", "Няма поправка от производителя.");
    }

    @Test
    void reasonOfAnyOtherChangeIsKeptToo() {
        change(TaskStatus.IN_PROGRESS, " Започвам с резервно копие. ");

        assertThat(history().getLast()).containsEntry("reason", "Започвам с резервно копие.");
    }

    @Test
    void riskWithoutReasonIsInvalidAndChangesNothing() {
        assertThatExceptionOfType(InvalidInputException.class)
                .isThrownBy(() -> change(TaskStatus.RISK_ACCEPTED, " "));

        assertUnchanged();
    }

    @Test
    void forbiddenTransitionChangesNothing() {
        assertThatExceptionOfType(InvalidTransitionException.class)
                .isThrownBy(() -> change(TaskStatus.VERIFIED, null));

        assertUnchanged();
    }

    @Test
    void missingTaskIsNotFound() {
        assertThatExceptionOfType(NotFoundException.class).isThrownBy(() ->
                taskService.changeStatus(0L, new ChangeStatusRequest(TaskStatus.IN_PROGRESS, null)));
    }

    private void assertUnchanged() {
        assertThat(taskRepository.findById(taskId).orElseThrow().getStatus()).isEqualTo(TaskStatus.OPEN);
        assertThat(history()).hasSize(1);
        assertThat(lastAudit()).containsEntry("action", "CREATE");
    }

    private TaskResponse change(TaskStatus status, String reason) {
        return taskService.changeStatus(taskId, new ChangeStatusRequest(status, reason));
    }

    private List<Map<String, Object>> history() {
        return jdbc.queryForList("SELECT * FROM task_status_history WHERE task_id = ? ORDER BY id", taskId);
    }

    private Map<String, Object> lastAudit() {
        return jdbc.queryForMap("SELECT * FROM audit_log ORDER BY id DESC LIMIT 1");
    }
}
