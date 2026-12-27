package bg.tues.vulntrack.task;

import bg.tues.vulntrack.user.AppUser;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToOne;
import java.time.Instant;
import org.hibernate.annotations.Immutable;

/** One change of the status of a task. Records are only added, the database refuses to change them. */
@Entity
@Immutable
public class TaskStatusHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "task_id", nullable = false)
    private RemediationTask task;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "changed_by", nullable = false)
    private AppUser changedBy;

    /** Null only in the record for the creation of the task. */
    @Enumerated(EnumType.STRING)
    @Column(length = 15)
    private TaskStatus oldStatus;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 15)
    private TaskStatus newStatus;

    private String reason;

    /** The record that this change undoes, or null. */
    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "undo_of_id", unique = true)
    private TaskStatusHistory undoOf;

    @Column(nullable = false)
    private Instant changedAt;

    /** For Hibernate only. */
    protected TaskStatusHistory() {
    }

    public TaskStatusHistory(
            RemediationTask task, AppUser changedBy, TaskStatus oldStatus, TaskStatus newStatus, String reason,
            TaskStatusHistory undoOf, Instant changedAt) {
        this.task = task;
        this.changedBy = changedBy;
        this.oldStatus = oldStatus;
        this.newStatus = newStatus;
        this.reason = reason;
        this.undoOf = undoOf;
        this.changedAt = changedAt;
    }

    public Long getId() {
        return id;
    }

    public RemediationTask getTask() {
        return task;
    }

    public AppUser getChangedBy() {
        return changedBy;
    }

    public TaskStatus getOldStatus() {
        return oldStatus;
    }

    public TaskStatus getNewStatus() {
        return newStatus;
    }

    public String getReason() {
        return reason;
    }

    public TaskStatusHistory getUndoOf() {
        return undoOf;
    }

    public Instant getChangedAt() {
        return changedAt;
    }
}
