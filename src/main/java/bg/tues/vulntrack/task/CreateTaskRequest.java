package bg.tues.vulntrack.task;

import jakarta.validation.constraints.NotNull;

/** The finding is in the address of the request, and the due date follows from its severity. */
public record CreateTaskRequest(@NotNull(message = "Изберете отговорник.") Long assigneeId) {
}
