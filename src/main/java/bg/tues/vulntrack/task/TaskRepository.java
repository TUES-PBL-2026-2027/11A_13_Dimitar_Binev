package bg.tues.vulntrack.task;

import java.util.Collection;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TaskRepository extends JpaRepository<RemediationTask, Long> {

    boolean existsByFindingIdAndStatusNotIn(Long findingId, Collection<TaskStatus> statuses);

    boolean existsByAssigneeIdAndStatusNotIn(Long assigneeId, Collection<TaskStatus> statuses);
}
