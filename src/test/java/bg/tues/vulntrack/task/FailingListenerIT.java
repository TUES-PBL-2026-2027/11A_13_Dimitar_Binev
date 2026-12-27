package bg.tues.vulntrack.task;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;

import bg.tues.vulntrack.finding.Finding;
import bg.tues.vulntrack.finding.FindingStatus;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationListener;
import org.springframework.context.PayloadApplicationEvent;
import org.springframework.context.event.ApplicationEventMulticaster;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * An error in one listener takes back the task, its history, the finding and the audit. The test has no
 * transaction of its own, because it checks the one of the service, so it deletes its data itself.
 */
class FailingListenerIT extends TaskIntegrationTest {

    @Autowired
    private TaskService taskService;

    @Autowired
    private ApplicationEventMulticaster listeners;

    @Autowired
    private TransactionTemplate transaction;

    @Autowired
    private JdbcTemplate jdbc;

    private String seenBeforeTheError;

    private final ApplicationListener<PayloadApplicationEvent<TaskStatusChanged>> failingListener =
            ApplicationListener.forPayload(event -> {
                seenBeforeTheError = state(event.findingId());
                throw new IllegalStateException("Listener failed");
            });

    @AfterEach
    void removeListenerAndData() {
        listeners.removeApplicationListener(failingListener);
        findingRepository.deleteAll();
        vulnerabilityRepository.deleteAll();
        jdbc.update("DELETE FROM cvss_vector");
        assetRepository.delete(server);
        userRepository.delete(engineer);
        userRepository.delete(analyst);
    }

    @Test
    void errorInAListenerRollsBackTheWholeOperation() {
        logIn(analyst);
        Finding finding = transaction.execute(status -> {
            Finding added = addFinding("9.8");
            added.updateStatus(FindingStatus.RESOLVED);
            return added;
        });
        String before = state(finding.getId());
        listeners.addApplicationListener(failingListener);

        assertThatIllegalStateException().isThrownBy(() ->
                taskService.create(finding.getId(), new CreateTaskRequest(engineer.getId())));

        assertThat(seenBeforeTheError).as("inside the transaction").isNotEqualTo(before);
        assertThat(state(finding.getId())).as("after the rollback").isEqualTo(before);
    }

    private String state(Long findingId) {
        return jdbc.queryForObject("""
                SELECT concat('tasks ', (SELECT count(*) FROM remediation_task),
                              ', history ', (SELECT count(*) FROM task_status_history),
                              ', task audit ', (SELECT count(*) FROM audit_log WHERE entity_type = 'TASK'),
                              ', finding ', (SELECT status FROM finding WHERE id = ?))""", String.class, findingId);
    }
}
