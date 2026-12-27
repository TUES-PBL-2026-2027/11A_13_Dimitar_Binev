package bg.tues.vulntrack.task;

/** Moves the task to the next status. Accepting the risk needs a reason and has its own command. */
public class ChangeStatusCommand implements TaskCommand {

    private final RemediationTask task;
    private final TaskStatus newStatus;
    private TaskStatus oldStatus;

    public ChangeStatusCommand(RemediationTask task, TaskStatus newStatus) {
        this.task = task;
        this.newStatus = newStatus;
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
        return null;
    }
}
