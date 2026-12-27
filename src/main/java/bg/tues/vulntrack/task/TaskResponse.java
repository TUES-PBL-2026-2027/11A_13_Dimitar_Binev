package bg.tues.vulntrack.task;

import bg.tues.vulntrack.finding.Finding;
import java.time.LocalDate;

public record TaskResponse(
        Long id, Long findingId, String assetName, String cveId, TaskStatus status, LocalDate dueDate,
        Long assigneeId, String assigneeName, String createdByName) {

    static TaskResponse from(RemediationTask task) {
        Finding finding = task.getFinding();
        return new TaskResponse(
                task.getId(), finding.getId(), finding.getAsset().getName(), finding.getVulnerability().getCveId(),
                task.getStatus(), task.getDueDate(), task.getAssignee().getId(), task.getAssignee().getFullName(),
                task.getCreatedBy().getFullName());
    }
}
