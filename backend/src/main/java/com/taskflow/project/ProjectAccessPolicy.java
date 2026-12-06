package com.taskflow.project;

import com.taskflow.common.exception.ResourceNotFoundException;
import com.taskflow.common.security.Actor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * The one place that answers "may this user touch this project?".
 * <ul>
 *   <li>Admins pass every check.</li>
 *   <li>Members can view. Non-members get 404, so a project's existence is not revealed.</li>
 *   <li>Only the owner (or an Admin) can manage: edit, delete, add or remove members.</li>
 * </ul>
 * Services call it explicitly at the start of each method, which keeps the rules readable
 * and easy to unit test, unlike security expressions hidden in annotation strings.
 */
@Component
public class ProjectAccessPolicy {

    private final ProjectRepository projectRepository;
    private final ProjectMemberRepository memberRepository;

    public ProjectAccessPolicy(ProjectRepository projectRepository, ProjectMemberRepository memberRepository) {
        this.projectRepository = projectRepository;
        this.memberRepository = memberRepository;
    }

    /** Returns the project if the actor may see it; otherwise 404. */
    @Transactional(readOnly = true)
    public Project requireViewable(Long projectId, Actor actor) {
        Project project = projectRepository.findWithOwnerById(projectId)
                .orElseThrow(() -> new ResourceNotFoundException("Project", projectId));
        if (!actor.isAdmin() && !memberRepository.existsByProjectIdAndUserId(projectId, actor.id())) {
            throw new ResourceNotFoundException("Project", projectId);
        }
        return project;
    }

    /** Returns the project if the actor may manage it; 404 for outsiders, 403 for members who are not the owner. */
    @Transactional(readOnly = true)
    public Project requireManageable(Long projectId, Actor actor) {
        Project project = requireViewable(projectId, actor);
        if (!actor.isAdmin() && !project.isOwnedBy(actor.id())) {
            throw new AccessDeniedException("Only the project owner or an Admin can do this");
        }
        return project;
    }
}
