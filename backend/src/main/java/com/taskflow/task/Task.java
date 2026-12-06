package com.taskflow.task;

import com.taskflow.common.persistence.BaseEntity;
import com.taskflow.project.Project;
import com.taskflow.user.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(name = "tasks")
public class Task extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "project_id", nullable = false, updatable = false)
    private Project project;

    @Column(nullable = false, length = 200)
    private String title;

    @Column(columnDefinition = "text")
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TaskStatus status = TaskStatus.TODO;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TaskPriority priority = TaskPriority.MEDIUM;

    /** Filled by the database from {@code priority}; used only for sorting. */
    @Column(name = "priority_rank", insertable = false, updatable = false)
    private Short priorityRank;

    @Column(name = "due_date")
    private LocalDate dueDate;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "assignee_id")
    private User assignee;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "reporter_id", nullable = false, updatable = false)
    private User reporter;

    @Column(name = "completed_at")
    private Instant completedAt;

    /**
     * Optimistic lock: every update increments it, and an update based on an older value fails.
     * Two people dragging the same card cannot silently overwrite each other.
     */
    @Version
    @Column(nullable = false)
    private long version;

    protected Task() {
    }

    public Task(Project project, User reporter, String title, String description,
                TaskPriority priority, LocalDate dueDate) {
        this.project = project;
        this.reporter = reporter;
        edit(title, description, priority, dueDate);
    }

    public void edit(String title, String description, TaskPriority priority, LocalDate dueDate) {
        this.title = title.trim();
        this.description = description == null || description.isBlank() ? null : description.trim();
        this.priority = priority == null ? TaskPriority.MEDIUM : priority;
        this.dueDate = dueDate;
    }

    /** Keeps {@code completedAt} in step with the status: set on entering Done, cleared on leaving it. */
    public void moveTo(TaskStatus newStatus, Instant now) {
        if (newStatus == TaskStatus.DONE && status != TaskStatus.DONE) {
            completedAt = now;
        } else if (newStatus != TaskStatus.DONE) {
            completedAt = null;
        }
        status = newStatus;
    }

    public void assignTo(User user) {
        this.assignee = user;
    }

    public boolean isOverdue(LocalDate today) {
        return dueDate != null && dueDate.isBefore(today) && status != TaskStatus.DONE;
    }

    public boolean isReportedBy(Long userId) {
        return reporter.getId().equals(userId);
    }

    public boolean isAssignedTo(Long userId) {
        return assignee != null && assignee.getId().equals(userId);
    }

    public Project getProject() {
        return project;
    }

    public String getTitle() {
        return title;
    }

    public String getDescription() {
        return description;
    }

    public TaskStatus getStatus() {
        return status;
    }

    public TaskPriority getPriority() {
        return priority;
    }

    public LocalDate getDueDate() {
        return dueDate;
    }

    public User getAssignee() {
        return assignee;
    }

    public User getReporter() {
        return reporter;
    }

    public Instant getCompletedAt() {
        return completedAt;
    }

    public long getVersion() {
        return version;
    }
}
