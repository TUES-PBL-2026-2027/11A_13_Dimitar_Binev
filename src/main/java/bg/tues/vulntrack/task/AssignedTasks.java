package bg.tues.vulntrack.task;

import bg.tues.vulntrack.user.AssignedWork;
import org.springframework.stereotype.Component;

@Component
public class AssignedTasks implements AssignedWork {

    private final TaskRepository taskRepository;

    public AssignedTasks(TaskRepository taskRepository) {
        this.taskRepository = taskRepository;
    }

    @Override
    public boolean hasUnfinished(Long userId) {
        return taskRepository.existsByAssigneeIdAndStatusNotIn(userId, TaskStatus.FINISHED);
    }
}
