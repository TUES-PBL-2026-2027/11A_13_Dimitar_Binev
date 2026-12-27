package bg.tues.vulntrack.task;

import bg.tues.vulntrack.user.AppUser;
import java.time.Clock;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

/**
 * Invoker: executes every command in the same way, whatever it does. Each change becomes a record in the
 * database and an event. It is called inside the transaction of the service, so all of it happens or none.
 */
@Component
public class CommandHistory {

    private final TaskStatusHistoryRepository historyRepository;
    private final ApplicationEventPublisher eventPublisher;
    private final Clock clock;

    public CommandHistory(
            TaskStatusHistoryRepository historyRepository, ApplicationEventPublisher eventPublisher, Clock clock) {
        this.historyRepository = historyRepository;
        this.eventPublisher = eventPublisher;
        this.clock = clock;
    }

    /** The first record of a task. There is no command, because the creation cannot be undone. */
    public void recordCreation(RemediationTask task, AppUser user) {
        record(task, user, null, task.getStatus(), null);
    }

    public void execute(TaskCommand command, AppUser user) {
        command.execute();
        record(command.task(), user, command.oldStatus(), command.newStatus(), command.reason());
    }

    private void record(
            RemediationTask task, AppUser user, TaskStatus oldStatus, TaskStatus newStatus, String reason) {
        historyRepository.save(
                new TaskStatusHistory(task, user, oldStatus, newStatus, reason, null, clock.instant()));
        eventPublisher.publishEvent(new TaskStatusChanged(
                user.getId(), task.getId(), task.getFinding().getId(), oldStatus, newStatus));
    }
}
