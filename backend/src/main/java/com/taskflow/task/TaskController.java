package com.taskflow.task;

import com.taskflow.common.security.CurrentUser;
import com.taskflow.common.web.PageResponse;
import com.taskflow.task.dto.AssignTaskRequest;
import com.taskflow.task.dto.BoardResponse;
import com.taskflow.task.dto.CreateTaskRequest;
import com.taskflow.task.dto.TaskResponse;
import com.taskflow.task.dto.UpdateStatusRequest;
import com.taskflow.task.dto.UpdateTaskRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.net.URI;
import java.time.LocalDate;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
@Tag(name = "Tasks", description = "Tasks, the Kanban board and my tasks")
@SecurityRequirement(name = "bearerAuth")
@ApiResponse(responseCode = "401", description = "Missing, invalid or expired access token",
        content = @Content(mediaType = TaskController.PROBLEM_JSON, schema = @Schema(implementation = ProblemDetail.class)))
public class TaskController {

    static final String PROBLEM_JSON = "application/problem+json";

    private final TaskService taskService;

    public TaskController(TaskService taskService) {
        this.taskService = taskService;
    }

    @GetMapping("/projects/{projectId}/tasks")
    @Operation(summary = "Search a project's tasks (members, Admin)",
            description = "All filters are optional and combined with AND. "
                    + "Sortable by title, status, priority, dueDate, createdAt, updatedAt.")
    @ApiResponse(responseCode = "200", description = "A page of tasks")
    @ApiResponse(responseCode = "400", description = "Unknown sort field or invalid filter value",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "404", description = "No such project, or you are not a member",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ProblemDetail.class)))
    public PageResponse<TaskResponse> search(
            @PathVariable Long projectId,
            @Parameter(description = "Text in the title or description") @RequestParam(required = false) String search,
            @RequestParam(required = false) TaskStatus status,
            @RequestParam(required = false) TaskPriority priority,
            @RequestParam(required = false) Long assigneeId,
            @Parameter(description = "Due on or after (yyyy-MM-dd)")
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dueFrom,
            @Parameter(description = "Due on or before (yyyy-MM-dd)")
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dueTo,
            @Parameter(description = "true = only tasks past their due date and not Done")
            @RequestParam(required = false) Boolean overdue,
            @ParameterObject @PageableDefault(sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable,
            @AuthenticationPrincipal Jwt jwt) {
        TaskFilter filter = new TaskFilter(search, status, priority, assigneeId, dueFrom, dueTo, overdue);
        return taskService.search(projectId, filter, pageable, CurrentUser.actor(jwt));
    }

    @PostMapping("/projects/{projectId}/tasks")
    @Operation(summary = "Create a task (members, Admin)", description = "You become the reporter. New tasks start in To Do.")
    @ApiResponse(responseCode = "201", description = "Task created")
    @ApiResponse(responseCode = "400", description = "Invalid fields, a past due date, or an assignee who is not a member",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "404", description = "No such project, or you are not a member",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ProblemDetail.class)))
    public ResponseEntity<TaskResponse> create(@PathVariable Long projectId, @Valid @RequestBody CreateTaskRequest request,
                                               @AuthenticationPrincipal Jwt jwt) {
        TaskResponse created = taskService.create(projectId, request, CurrentUser.actor(jwt));
        return ResponseEntity.created(URI.create("/api/v1/tasks/" + created.id())).body(created);
    }

    @GetMapping("/projects/{projectId}/board")
    @Operation(summary = "Kanban board: tasks grouped into To Do, In Progress and Done (members, Admin)",
            description = "Cards are ordered by priority (highest first), then due date.")
    @ApiResponse(responseCode = "200", description = "Three columns, always in board order")
    @ApiResponse(responseCode = "404", description = "No such project, or you are not a member",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ProblemDetail.class)))
    public BoardResponse board(
            @PathVariable Long projectId,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) TaskPriority priority,
            @RequestParam(required = false) Long assigneeId,
            @AuthenticationPrincipal Jwt jwt) {
        TaskFilter filter = new TaskFilter(search, null, priority, assigneeId, null, null, null);
        return taskService.board(projectId, filter, CurrentUser.actor(jwt));
    }

    @GetMapping("/tasks/mine")
    @Operation(summary = "Tasks assigned to me, across all my projects")
    @ApiResponse(responseCode = "200", description = "A page of tasks")
    public PageResponse<TaskResponse> mine(
            @RequestParam(required = false) TaskStatus status,
            @ParameterObject @PageableDefault(sort = "dueDate", direction = Sort.Direction.ASC) Pageable pageable,
            @AuthenticationPrincipal Jwt jwt) {
        return taskService.mine(status, pageable, CurrentUser.actor(jwt));
    }

    @GetMapping("/tasks/{taskId}")
    @Operation(summary = "Get one task (members, Admin)")
    @ApiResponse(responseCode = "200", description = "The task")
    @ApiResponse(responseCode = "404", description = "No such task, or you are not a member of its project",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ProblemDetail.class)))
    public TaskResponse get(@PathVariable Long taskId, @AuthenticationPrincipal Jwt jwt) {
        return taskService.get(taskId, CurrentUser.actor(jwt));
    }

    @PutMapping("/tasks/{taskId}")
    @Operation(summary = "Edit title, description, priority and due date (reporter, owner, Admin)")
    @ApiResponse(responseCode = "200", description = "Task updated; the response carries the new version")
    @ApiResponse(responseCode = "400", description = "Invalid fields, listed in errors[]",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "403", description = "You are a member but not the reporter or owner",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "404", description = "No such task, or you are not a member of its project",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "409", description = "The task changed since you read it (stale version)",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ProblemDetail.class)))
    public TaskResponse update(@PathVariable Long taskId, @Valid @RequestBody UpdateTaskRequest request,
                               @AuthenticationPrincipal Jwt jwt) {
        return taskService.update(taskId, request, CurrentUser.actor(jwt));
    }

    @PatchMapping("/tasks/{taskId}/status")
    @Operation(summary = "Move a task between columns (assignee, reporter, owner, Admin)")
    @ApiResponse(responseCode = "200", description = "Status changed; the response carries the new version")
    @ApiResponse(responseCode = "400", description = "Missing or unknown status or version",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "403", description = "You are not allowed to move this task",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "404", description = "No such task, or you are not a member of its project",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "409", description = "The task changed since you read it (stale version)",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ProblemDetail.class)))
    public TaskResponse changeStatus(@PathVariable Long taskId, @Valid @RequestBody UpdateStatusRequest request,
                                     @AuthenticationPrincipal Jwt jwt) {
        return taskService.changeStatus(taskId, request.status(), request.version(), CurrentUser.actor(jwt));
    }

    @PatchMapping("/tasks/{taskId}/assignee")
    @Operation(summary = "Assign or unassign a task (owner, Admin)", description = "Send {\"assigneeId\": null} to unassign.")
    @ApiResponse(responseCode = "200", description = "Assignee changed")
    @ApiResponse(responseCode = "400", description = "The assignee is not a member of the project",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "403", description = "Only the project owner or an Admin can assign",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "404", description = "No such task, or you are not a member of its project",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ProblemDetail.class)))
    public TaskResponse assign(@PathVariable Long taskId, @RequestBody AssignTaskRequest request,
                               @AuthenticationPrincipal Jwt jwt) {
        return taskService.assign(taskId, request.assigneeId(), CurrentUser.actor(jwt));
    }

    @DeleteMapping("/tasks/{taskId}")
    @Operation(summary = "Delete a task (reporter, owner, Admin)")
    @ApiResponse(responseCode = "204", description = "Task deleted")
    @ApiResponse(responseCode = "403", description = "You are a member but not the reporter or owner",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "404", description = "No such task, or you are not a member of its project",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ProblemDetail.class)))
    public ResponseEntity<Void> delete(@PathVariable Long taskId, @AuthenticationPrincipal Jwt jwt) {
        taskService.delete(taskId, CurrentUser.actor(jwt));
        return ResponseEntity.noContent().build();
    }
}
