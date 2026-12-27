package bg.tues.vulntrack.task;

import bg.tues.vulntrack.common.InvalidInputException;

/** Closes the task without a fix. Somebody has to write down why. */
public class AcceptRiskCommand implements TaskCommand {

    private final RemediationTask task;
    private final String reason;
    private TaskStatus oldStatus;

    public AcceptRiskCommand(RemediationTask task, String reason) {
        if (reason == null || reason.isBlank()) {
            throw new InvalidInputException("Приемането на риска изисква причина.");
        }
        this.task = task;
        this.reason = reason;
    }

    @Override
    public void execute() {
        oldStatus = task.getStatus();
        task.transitionTo(newStatus());
    }

    @Override
    public void undo() {
        task.revertTo(oldStatus);
    }

    @Override
    public RemediationTask task() {
        return task;
    }

    @Override
    public TaskStatus oldStatus() {
        return oldStatus;
    }

    @Override
    public TaskStatus newStatus() {
        return TaskStatus.RISK_ACCEPTED;
    }

    @Override
    public String reason() {
        return reason;
    }
}
