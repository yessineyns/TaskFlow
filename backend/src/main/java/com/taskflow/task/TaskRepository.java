package com.taskflow.task;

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
}
