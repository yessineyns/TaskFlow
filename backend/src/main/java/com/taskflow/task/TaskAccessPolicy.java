package com.taskflow.task;

import com.taskflow.common.exception.ResourceNotFoundException;
import com.taskflow.common.security.Actor;
import com.taskflow.project.Project;
import com.taskflow.project.ProjectAccessPolicy;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;

/**
 * Task rules, built on top of the project rules:
 * <ul>
 *   <li>View: anyone who can view the project (members, Admin). Others get 404.</li>
 *   <li>Edit or delete: the reporter, the project owner, an Admin.</li>
 *   <li>Move between columns: the same people plus the assignee.</li>
 *   <li>Assign: the project owner or an Admin.</li>
 * </ul>
 */
@Component
public class TaskAccessPolicy {

    private final TaskRepository taskRepository;
    private final ProjectAccessPolicy projectAccessPolicy;

    public TaskAccessPolicy(TaskRepository taskRepository, ProjectAccessPolicy projectAccessPolicy) {
        this.taskRepository = taskRepository;
        this.projectAccessPolicy = projectAccessPolicy;
    }

    public Task requireViewable(Long taskId, Actor actor) {
        Task task = taskRepository.findDetailedById(taskId)
                .orElseThrow(() -> new ResourceNotFoundException("Task", taskId));
        try {
            projectAccessPolicy.requireViewable(task.getProject().getId(), actor);
        } catch (ResourceNotFoundException hidden) {
            // Report the task, not the project, as missing: the caller asked for a task.
            throw new ResourceNotFoundException("Task", taskId);
        }
        return task;
    }

    public Task requireEditable(Long taskId, Actor actor) {
        Task task = requireViewable(taskId, actor);
        if (!canEdit(task, actor)) {
            throw new AccessDeniedException("Only the reporter, the project owner or an Admin can edit this task");
        }
        return task;
    }

    public Task requireMovable(Long taskId, Actor actor) {
        Task task = requireViewable(taskId, actor);
        if (!canEdit(task, actor) && !task.isAssignedTo(actor.id())) {
            throw new AccessDeniedException("Only the assignee, the reporter, the project owner or an Admin can move this task");
        }
        return task;
    }

    public Task requireAssignable(Long taskId, Actor actor) {
        Task task = requireViewable(taskId, actor);
        if (!actor.isAdmin() && !task.getProject().isOwnedBy(actor.id())) {
            throw new AccessDeniedException("Only the project owner or an Admin can assign tasks");
        }
        return task;
    }

    private static boolean canEdit(Task task, Actor actor) {
        Project project = task.getProject();
        return actor.isAdmin() || project.isOwnedBy(actor.id()) || task.isReportedBy(actor.id());
    }
}
