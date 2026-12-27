package bg.tues.vulntrack.task;

import bg.tues.vulntrack.common.DomainEvent;

/** A task was created (then there is no old status) or its status changed. */
public record TaskStatusChanged(
        Long actorId, Long taskId, Long findingId, TaskStatus oldStatus, TaskStatus newStatus)
        implements DomainEvent {

    @Override
    public String action() {
        return oldStatus == null ? "CREATE" : "STATUS_CHANGE";
    }

    @Override
    public String entityType() {
        return "TASK";
    }

    @Override
    public Long entityId() {
        return taskId;
    }

    @Override
    public String details() {
        return oldStatus == null ? newStatus.name() : oldStatus + " → " + newStatus;
    }
}
