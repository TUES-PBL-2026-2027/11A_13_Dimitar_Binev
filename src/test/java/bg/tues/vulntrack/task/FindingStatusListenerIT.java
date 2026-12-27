package bg.tues.vulntrack.task;

import static org.assertj.core.api.Assertions.assertThat;

import bg.tues.vulntrack.finding.Finding;
import bg.tues.vulntrack.finding.FindingStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Transactional;

/** The finding follows its task. Rolled back after each test. */
@Transactional
class FindingStatusListenerIT extends TaskIntegrationTest {

    @Autowired
    private TaskService taskService;

    private Finding finding;

    @BeforeEach
    void addFinding() {
        logIn(analyst);
        finding = addFinding("9.8");
    }

    @ParameterizedTest
    @CsvSource({
        "'',                                         OPEN",
        "IN_PROGRESS,                                OPEN",
        "'IN_PROGRESS,FIXED',                        OPEN",
        "'IN_PROGRESS,FIXED,REOPENED',               OPEN",
        "'IN_PROGRESS,FIXED,VERIFIED',               RESOLVED",
        "RISK_ACCEPTED,                              ACCEPTED",
        "'IN_PROGRESS,RISK_ACCEPTED',                ACCEPTED"
    })
    void findingFollowsTheTask(String path, FindingStatus expected) {
        Long taskId = createTask();
        if (!path.isEmpty()) {
            for (String status : path.split(",")) {
                taskService.changeStatus(taskId, new ChangeStatusRequest(TaskStatus.valueOf(status), "Причина"));
            }
        }

        assertThat(finding.getStatus()).isEqualTo(expected);
    }

    @Test
    void newTaskOpensAClosedFindingAgain() {
        taskService.changeStatus(createTask(), new ChangeStatusRequest(TaskStatus.RISK_ACCEPTED, "Причина"));
        assertThat(finding.getStatus()).isEqualTo(FindingStatus.ACCEPTED);

        createTask();

        assertThat(finding.getStatus()).isEqualTo(FindingStatus.OPEN);
    }

    private Long createTask() {
        return taskService.create(finding.getId(), new CreateTaskRequest(engineer.getId())).id();
    }
}
