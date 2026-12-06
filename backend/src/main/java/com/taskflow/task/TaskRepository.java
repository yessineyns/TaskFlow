package com.taskflow.task;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface TaskRepository extends JpaRepository<Task, Long>, JpaSpecificationExecutor<Task> {

    /** Everything a permission check and a response need, in one query. */
    @EntityGraph(attributePaths = {"project", "project.owner", "assignee", "reporter"})
    Optional<Task> findDetailedById(Long id);

    /** Lists load assignee and reporter with the tasks, avoiding one query per row. */
    @Override
    @EntityGraph(attributePaths = {"assignee", "reporter"})
    Page<Task> findAll(Specification<Task> spec, Pageable pageable);

    @Override
    @EntityGraph(attributePaths = {"assignee", "reporter"})
    List<Task> findAll(Specification<Task> spec, Sort sort);

    /** When someone leaves a project, their unfinished tasks there go back to unassigned. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update Task t set t.assignee = null, t.version = t.version + 1 "
            + "where t.project.id = :projectId and t.assignee.id = :userId and t.status <> com.taskflow.task.TaskStatus.DONE")
    int unassignOpenTasks(Long projectId, Long userId);

    // ---- Aggregates for the dashboard: counted in the database, never by loading tasks. ----

    @Query("select t.status as label, count(t) as total from Task t where t.project.id = :projectId group by t.status")
    List<Count<TaskStatus>> countByStatus(Long projectId);

    @Query("select t.priority as label, count(t) as total from Task t where t.project.id = :projectId group by t.priority")
    List<Count<TaskPriority>> countByPriority(Long projectId);

    long countByProjectIdAndDueDateBeforeAndStatusNot(Long projectId, LocalDate date, TaskStatus status);

    long countByProjectIdAndAssigneeIsNullAndStatusNot(Long projectId, TaskStatus status);

    long countByProjectIdAndCompletedAtGreaterThanEqual(Long projectId, Instant since);

    /** Open work per assignee in one grouped query. */
    @Query("select t.assignee.id as userId, "
            + "sum(case when t.status = com.taskflow.task.TaskStatus.TODO then 1 else 0 end) as todo, "
            + "sum(case when t.status = com.taskflow.task.TaskStatus.IN_PROGRESS then 1 else 0 end) as inProgress, "
            + "sum(case when t.dueDate < :today then 1 else 0 end) as overdue "
            + "from Task t where t.project.id = :projectId and t.assignee is not null "
            + "and t.status <> com.taskflow.task.TaskStatus.DONE group by t.assignee.id")
    List<AssigneeLoad> openWorkloadByAssignee(Long projectId, LocalDate today);

    long countByAssigneeIdAndStatusNot(Long assigneeId, TaskStatus status);

    long countByAssigneeIdAndStatus(Long assigneeId, TaskStatus status);

    long countByAssigneeIdAndDueDateBeforeAndStatusNot(Long assigneeId, LocalDate date, TaskStatus status);

    long countByAssigneeIdAndDueDateBetweenAndStatusNot(Long assigneeId, LocalDate from, LocalDate to, TaskStatus status);

    interface Count<K> {
        K getLabel();

        long getTotal();
    }

    interface AssigneeLoad {
        Long getUserId();

        long getTodo();

        long getInProgress();

        long getOverdue();
    }
}
