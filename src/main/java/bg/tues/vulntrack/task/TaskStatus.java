package bg.tues.vulntrack.task;

import java.util.Set;

/** The life cycle of a task. VERIFIED and RISK_ACCEPTED are final. */
public enum TaskStatus {
    OPEN,
    IN_PROGRESS,
    FIXED,
    VERIFIED,
    REOPENED,
    RISK_ACCEPTED;

    /** The final statuses, the same as in the unique index for one unfinished task per finding. */
    public static final Set<TaskStatus> FINISHED = Set.of(VERIFIED, RISK_ACCEPTED);

    public boolean canTransitionTo(TaskStatus next) {
        return switch (this) {
            case OPEN -> next == IN_PROGRESS || next == RISK_ACCEPTED;
            case IN_PROGRESS -> next == FIXED || next == RISK_ACCEPTED;
            case FIXED -> next == VERIFIED || next == REOPENED;
            case REOPENED -> next == IN_PROGRESS;
            case VERIFIED, RISK_ACCEPTED -> false;
        };
    }
}
