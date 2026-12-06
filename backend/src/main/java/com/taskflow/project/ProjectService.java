package com.taskflow.project;

import com.taskflow.common.exception.BadRequestException;
import com.taskflow.common.exception.ConflictException;
import com.taskflow.common.exception.ResourceNotFoundException;
import com.taskflow.common.security.Actor;
import com.taskflow.common.web.PageResponse;
import com.taskflow.common.web.SortableFields;
import com.taskflow.project.dto.MemberResponse;
import com.taskflow.project.dto.ProjectRequest;
import com.taskflow.project.dto.ProjectResponse;
import com.taskflow.task.TaskRepository;
import com.taskflow.user.User;
import com.taskflow.user.UserRepository;
import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ProjectService {

    static final SortableFields SORTABLE = SortableFields.of("name", "createdAt", "updatedAt");

    private final ProjectRepository projectRepository;
    private final ProjectMemberRepository memberRepository;
    private final UserRepository userRepository;
    private final ProjectAccessPolicy accessPolicy;
    private final TaskRepository taskRepository;
    private final Clock clock;

    public ProjectService(ProjectRepository projectRepository, ProjectMemberRepository memberRepository,
                          UserRepository userRepository, ProjectAccessPolicy accessPolicy,
                          TaskRepository taskRepository, Clock clock) {
        this.projectRepository = projectRepository;
        this.memberRepository = memberRepository;
        this.userRepository = userRepository;
        this.accessPolicy = accessPolicy;
        this.taskRepository = taskRepository;
        this.clock = clock;
    }

    /** The creator becomes owner and first member. Role check (Admin or Manager) is on the controller. */
    @Transactional
    public ProjectResponse create(ProjectRequest request, Actor actor) {
        User owner = userRepository.findById(actor.id())
                .orElseThrow(() -> new ResourceNotFoundException("User", actor.id()));
        Project project = projectRepository.save(new Project(request.name(), request.description(), owner));
        memberRepository.save(new ProjectMember(project, owner, clock.instant()));
        return ProjectMapper.toResponse(project, 1);
    }

    /** Projects the actor belongs to (all projects for Admins), optionally filtered by text. */
    @Transactional(readOnly = true)
    public PageResponse<ProjectResponse> search(String search, Pageable pageable, Actor actor) {
        Long memberFilter = actor.isAdmin() ? null : actor.id();
        Page<Project> page = projectRepository.findAll(
                ProjectSpecifications.visibleTo(memberFilter, search), SORTABLE.validate(pageable));

        List<Long> ids = page.getContent().stream().map(Project::getId).toList();
        Map<Long, Long> counts = ids.isEmpty() ? Map.of() : memberRepository.countByProjectIds(ids).stream()
                .collect(Collectors.toMap(
                        ProjectMemberRepository.MemberCount::getProjectId,
                        ProjectMemberRepository.MemberCount::getMembers));

        return PageResponse.from(page, project -> ProjectMapper.toResponse(project, counts.getOrDefault(project.getId(), 0L)));
    }

    @Transactional(readOnly = true)
    public ProjectResponse get(Long projectId, Actor actor) {
        Project project = accessPolicy.requireViewable(projectId, actor);
        return ProjectMapper.toResponse(project, memberRepository.countByProjectId(projectId));
    }

    @Transactional
    public ProjectResponse update(Long projectId, ProjectRequest request, Actor actor) {
        Project project = accessPolicy.requireManageable(projectId, actor);
        project.rename(request.name(), request.description());
        return ProjectMapper.toResponse(project, memberRepository.countByProjectId(projectId));
    }

    /** Members and tasks are removed by ON DELETE CASCADE in the database. */
    @Transactional
    public void delete(Long projectId, Actor actor) {
        Project project = accessPolicy.requireManageable(projectId, actor);
        projectRepository.delete(project);
    }

    @Transactional(readOnly = true)
    public List<MemberResponse> members(Long projectId, Actor actor) {
        Project project = accessPolicy.requireViewable(projectId, actor);
        return memberRepository.findAllWithUserByProjectId(projectId).stream()
                .map(member -> ProjectMapper.toMemberResponse(member, project))
                .toList();
    }

    @Transactional
    public MemberResponse addMember(Long projectId, String email, Actor actor) {
        Project project = accessPolicy.requireManageable(projectId, actor);
        User user = userRepository.findByEmail(User.normalizeEmail(email))
                .orElseThrow(() -> new ResourceNotFoundException("User with email", email));
        if (!user.isEnabled()) {
            throw new BadRequestException("This account is disabled and cannot join projects");
        }
        if (memberRepository.existsByProjectIdAndUserId(projectId, user.getId())) {
            throw new ConflictException("This user is already a member of the project");
        }
        ProjectMember member = memberRepository.save(new ProjectMember(project, user, clock.instant()));
        return ProjectMapper.toMemberResponse(member, project);
    }

    /** The removed member's unfinished tasks in this project become unassigned. */
    @Transactional
    public void removeMember(Long projectId, Long userId, Actor actor) {
        Project project = accessPolicy.requireManageable(projectId, actor);
        if (project.isOwnedBy(userId)) {
            throw new ConflictException("The project owner cannot be removed");
        }
        ProjectMember member = memberRepository.findByProjectIdAndUserId(projectId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Member", userId));
        taskRepository.unassignOpenTasks(projectId, userId);
        memberRepository.delete(member);
    }
}
