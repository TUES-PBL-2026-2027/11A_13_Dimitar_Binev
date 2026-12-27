package bg.tues.vulntrack.task;

import org.springframework.data.repository.Repository;

/** Extends the empty Repository, so that there is no method to change or delete a record. */
public interface TaskStatusHistoryRepository extends Repository<TaskStatusHistory, Long> {

    TaskStatusHistory save(TaskStatusHistory entry);
}
