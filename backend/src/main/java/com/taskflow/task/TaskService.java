package com.taskflow.task;

import com.taskflow.common.exception.BadRequestException;
import com.taskflow.common.exception.ConflictException;
import com.taskflow.common.exception.ResourceNotFoundException;
import com.taskflow.common.security.Actor;
import com.taskflow.common.web.PageResponse;
import com.taskflow.common.web.SortableFields;
import com.taskflow.project.Project;
import com.taskflow.project.ProjectAccessPolicy;
import com.taskflow.project.ProjectMemberRepository;
import com.taskflow.task.dto.BoardResponse;
import com.taskflow.task.dto.CreateTaskRequest;
import com.taskflow.task.dto.TaskResponse;
import com.taskflow.task.dto.UpdateTaskRequest;
import com.taskflow.user.User;
import com.taskflow.user.UserRepository;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TaskService {

    static final SortableFields SORTABLE = SortableFields
            .of("title", "status", "priority", "dueDate", "createdAt", "updatedAt")
            .withAlias("priority", "priorityRank");

    /** Board cards: most urgent first, then by due date (no date last), then oldest first. */
    static final Sort BOARD_ORDER = Sort.by(
            Sort.Order.desc("priorityRank"),
            Sort.Order.asc("dueDate").nullsLast(),
            Sort.Order.asc("createdAt"));

    private static final String STALE = "This task was changed by someone else. Reload it and try again.";

    private final TaskRepository taskRepository;
    private final ProjectMemberRepository memberRepository;
    private final UserRepository userRepository;
    private final ProjectAccessPolicy projectAccessPolicy;
    private final TaskAccessPolicy taskAccessPolicy;
    private final Clock clock;

    public TaskService(TaskRepository taskRepository, ProjectMemberRepository memberRepository,
                       UserRepository userRepository, ProjectAccessPolicy projectAccessPolicy,
                       TaskAccessPolicy taskAccessPolicy, Clock clock) {
        this.taskRepository = taskRepository;
        this.memberRepository = memberRepository;
        this.userRepository = userRepository;
        this.projectAccessPolicy = projectAccessPolicy;
        this.taskAccessPolicy = taskAccessPolicy;
        this.clock = clock;
    }

    /** Any member can create a task; they become its reporter. */
    @Transactional
    public TaskResponse create(Long projectId, CreateTaskRequest request, Actor actor) {
        Project project = projectAccessPolicy.requireViewable(projectId, actor);
        User reporter = userRepository.findById(actor.id())
                .orElseThrow(() -> new ResourceNotFoundException("User", actor.id()));
        Task task = new Task(project, reporter, request.title(), request.description(),
                request.priority(), request.dueDate());
        if (request.assigneeId() != null) {
            task.assignTo(requireMember(projectId, request.assigneeId()));
        }
        return toResponse(taskRepository.save(task));
    }

    @Transactional(readOnly = true)
    public PageResponse<TaskResponse> search(Long projectId, TaskFilter filter, Pageable pageable, Actor actor) {
        projectAccessPolicy.requireViewable(projectId, actor);
        LocalDate today = today();
        Specification<Task> spec = TaskSpecifications.inProject(projectId)
                .and(TaskSpecifications.matching(filter, today));
        return PageResponse.from(taskRepository.findAll(spec, SORTABLE.validate(pageable)),
                task -> TaskMapper.toResponse(task, today));
    }

    /** Tasks assigned to the caller across all their projects. */
    @Transactional(readOnly = true)
    public PageResponse<TaskResponse> mine(TaskStatus status, Pageable pageable, Actor actor) {
        TaskFilter filter = new TaskFilter(null, status, null, actor.id(), null, null, null);
        LocalDate today = today();
        return PageResponse.from(
                taskRepository.findAll(TaskSpecifications.matching(filter, today), SORTABLE.validate(pageable)),
                task -> TaskMapper.toResponse(task, today));
    }

    /** All matching tasks of a project, grouped into the three columns. */
    @Transactional(readOnly = true)
    public BoardResponse board(Long projectId, TaskFilter filter, Actor actor) {
        projectAccessPolicy.requireViewable(projectId, actor);
        LocalDate today = today();
        TaskFilter withoutStatus = new TaskFilter(filter.search(), null, filter.priority(), filter.assigneeId(),
                filter.dueFrom(), filter.dueTo(), filter.overdue());
        Map<TaskStatus, List<TaskResponse>> byStatus = taskRepository
                .findAll(TaskSpecifications.inProject(projectId).and(TaskSpecifications.matching(withoutStatus, today)),
                        BOARD_ORDER)
                .stream()
                .map(task -> TaskMapper.toResponse(task, today))
                .collect(Collectors.groupingBy(TaskResponse::status));
        List<BoardResponse.Column> columns = Arrays.stream(TaskStatus.values())
                .map(status -> new BoardResponse.Column(status, byStatus.getOrDefault(status, List.of())))
                .toList();
        return new BoardResponse(projectId, columns);
    }

    @Transactional(readOnly = true)
    public TaskResponse get(Long taskId, Actor actor) {
        return toResponse(taskAccessPolicy.requireViewable(taskId, actor));
    }

    @Transactional
    public TaskResponse update(Long taskId, UpdateTaskRequest request, Actor actor) {
        Task task = taskAccessPolicy.requireEditable(taskId, actor);
        requireCurrentVersion(task, request.version());
        task.edit(request.title(), request.description(), request.priority(), request.dueDate());
        return toResponseAfterFlush(task);
    }

    @Transactional
    public TaskResponse changeStatus(Long taskId, TaskStatus status, long version, Actor actor) {
        Task task = taskAccessPolicy.requireMovable(taskId, actor);
        requireCurrentVersion(task, version);
        task.moveTo(status, clock.instant());
        return toResponseAfterFlush(task);
    }

    @Transactional
    public TaskResponse assign(Long taskId, Long assigneeId, Actor actor) {
        Task task = taskAccessPolicy.requireAssignable(taskId, actor);
        task.assignTo(assigneeId == null ? null : requireMember(task.getProject().getId(), assigneeId));
        return toResponseAfterFlush(task);
    }

    @Transactional
    public void delete(Long taskId, Actor actor) {
        taskRepository.delete(taskAccessPolicy.requireEditable(taskId, actor));
    }

    private User requireMember(Long projectId, Long userId) {
        if (!memberRepository.existsByProjectIdAndUserId(projectId, userId)) {
            throw new BadRequestException("The assignee must be a member of this project");
        }
        return userRepository.findById(userId).orElseThrow(() -> new ResourceNotFoundException("User", userId));
    }

    /** Fast, friendly check; {@code @Version} still guards the race between this check and the commit. */
    private static void requireCurrentVersion(Task task, long expected) {
        if (task.getVersion() != expected) {
            throw new ConflictException(STALE);
        }
    }

    /** Flush first so the response carries the incremented version and update time. */
    private TaskResponse toResponseAfterFlush(Task task) {
        taskRepository.flush();
        return toResponse(task);
    }

    private TaskResponse toResponse(Task task) {
        return TaskMapper.toResponse(task, today());
    }

    private LocalDate today() {
        return LocalDate.now(clock);
    }
}
