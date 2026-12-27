package bg.tues.vulntrack.task;

/** Moves the task to the next status, with an optional reason. Accepting the risk has its own command. */
public class ChangeStatusCommand implements TaskCommand {

    private final RemediationTask task;
    private final TaskStatus newStatus;
    private final String reason;
    private TaskStatus oldStatus;

    public ChangeStatusCommand(RemediationTask task, TaskStatus newStatus, String reason) {
        this.task = task;
        this.newStatus = newStatus;
        this.reason = reason;
    }

    @Override
    public void execute() {
        oldStatus = task.getStatus();
        task.transitionTo(newStatus);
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
        return newStatus;
    }

    @Override
    public String reason() {
        return reason;
    }
}
