package bg.tues.vulntrack.task;

/**
 * Command: one change of the status of a task as an object that can be executed and undone. It changes only
 * the task; {@link CommandHistory} writes the history and publishes the event.
 */
public interface TaskCommand {

    /** Throws an InvalidTransitionException if the change is not allowed. */
    void execute();

    void undo();

    RemediationTask task();

    /** The status before the change. Known only after {@link #execute()}. */
    TaskStatus oldStatus();

    TaskStatus newStatus();

    /** The written reason, or null if the change does not need one. */
    String reason();
}
