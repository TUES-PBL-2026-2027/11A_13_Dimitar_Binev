package bg.tues.vulntrack.task;

public interface TaskService {

    /** Assigns the finding to an engineer. The severity of the vulnerability sets the due date. */
    TaskResponse create(Long findingId, CreateTaskRequest request);

    /** Moves the task along its life cycle. RISK_ACCEPTED needs a reason. */
    TaskResponse changeStatus(Long id, ChangeStatusRequest request);
}
