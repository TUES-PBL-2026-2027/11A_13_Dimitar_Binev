package bg.tues.vulntrack.task;

import bg.tues.vulntrack.common.BaseEntity;
import bg.tues.vulntrack.common.InvalidTransitionException;
import bg.tues.vulntrack.finding.Finding;
import bg.tues.vulntrack.user.AppUser;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Version;
import java.time.LocalDate;

/** The work of an engineer on one finding. There is no setter for the status, only allowed transitions. */
@Entity
public class RemediationTask extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "finding_id", nullable = false)
    private Finding finding;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "assignee_id", nullable = false)
    private AppUser assignee;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "created_by", nullable = false)
    private AppUser createdBy;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 15)
    private TaskStatus status = TaskStatus.OPEN;

    @Column(nullable = false)
    private LocalDate dueDate;

    /** Hibernate refuses a change that is based on an older version of the row. */
    @Version
    @Column(nullable = false)
    private int version;

    /** For Hibernate only. */
    protected RemediationTask() {
    }

    public RemediationTask(Finding finding, AppUser assignee, AppUser createdBy, LocalDate dueDate) {
        this.finding = finding;
        this.assignee = assignee;
        this.createdBy = createdBy;
        this.dueDate = dueDate;
    }

    public void transitionTo(TaskStatus newStatus) {
        if (!status.canTransitionTo(newStatus)) {
            throw new InvalidTransitionException(
                    "Задачата не може да премине от " + status + " в " + newStatus + ".");
        }
        status = newStatus;
    }

    /** Only for Undo, which goes back against the allowed transitions. Not visible outside the package. */
    void revertTo(TaskStatus oldStatus) {
        status = oldStatus;
    }

    public boolean isAssignedTo(Long userId) {
        return assignee.getId().equals(userId);
    }

    public Finding getFinding() {
        return finding;
    }

    public AppUser getAssignee() {
        return assignee;
    }

    public AppUser getCreatedBy() {
        return createdBy;
    }

    public TaskStatus getStatus() {
        return status;
    }

    public LocalDate getDueDate() {
        return dueDate;
    }

    public int getVersion() {
        return version;
    }
}
