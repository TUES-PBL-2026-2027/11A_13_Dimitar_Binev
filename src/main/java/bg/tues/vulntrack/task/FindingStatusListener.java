package bg.tues.vulntrack.task;

import bg.tues.vulntrack.finding.Finding;
import bg.tues.vulntrack.finding.FindingRepository;
import bg.tues.vulntrack.finding.FindingStatus;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * Observer: keeps the status of a finding in step with its last changed task. It runs in the transaction of
 * the change, so an error here takes back the change of the task too.
 *
 * <p>It is in this package and not in finding, so that finding does not depend on task.
 */
@Component
public class FindingStatusListener {

    private final FindingRepository findingRepository;

    public FindingStatusListener(FindingRepository findingRepository) {
        this.findingRepository = findingRepository;
    }

    @EventListener
    public void on(TaskStatusChanged event) {
        Finding finding = findingRepository.findById(event.findingId()).orElseThrow();
        finding.updateStatus(statusFor(event.newStatus()));
    }

    /** Every status is translated, so a new task or an Undo opens a closed finding again. */
    private static FindingStatus statusFor(TaskStatus taskStatus) {
        return switch (taskStatus) {
            case VERIFIED -> FindingStatus.RESOLVED;
            case RISK_ACCEPTED -> FindingStatus.ACCEPTED;
            case OPEN, IN_PROGRESS, FIXED, REOPENED -> FindingStatus.OPEN;
        };
    }
}
