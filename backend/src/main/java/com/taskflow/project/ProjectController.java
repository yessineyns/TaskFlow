package com.taskflow.project;

import com.taskflow.common.security.CurrentUser;
import com.taskflow.common.web.PageResponse;
import com.taskflow.project.dto.AddMemberRequest;
import com.taskflow.project.dto.MemberResponse;
import com.taskflow.project.dto.ProjectRequest;
import com.taskflow.project.dto.ProjectResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/projects")
@Tag(name = "Projects", description = "Projects and their members")
@SecurityRequirement(name = "bearerAuth")
@ApiResponse(responseCode = "401", description = "Missing, invalid or expired access token",
        content = @Content(mediaType = ProjectController.PROBLEM_JSON, schema = @Schema(implementation = ProblemDetail.class)))
public class ProjectController {

    static final String PROBLEM_JSON = "application/problem+json";

    private final ProjectService projectService;

    public ProjectController(ProjectService projectService) {
        this.projectService = projectService;
    }

    @GetMapping
    @Operation(summary = "Projects I belong to (Admins see all)", description = "Sortable by name, createdAt, updatedAt.")
    @ApiResponse(responseCode = "200", description = "A page of projects")
    @ApiResponse(responseCode = "400", description = "Unknown sort field",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ProblemDetail.class)))
    public PageResponse<ProjectResponse> search(
            @RequestParam(required = false) String search,
            @ParameterObject @PageableDefault(sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable,
            @AuthenticationPrincipal Jwt jwt) {
        return projectService.search(search, pageable, CurrentUser.actor(jwt));
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    @Operation(summary = "Create a project (Admin, Manager)", description = "The creator becomes owner and first member.")
    @ApiResponse(responseCode = "201", description = "Project created")
    @ApiResponse(responseCode = "400", description = "Invalid fields, listed in errors[]",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "403", description = "Employees cannot create projects",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ProblemDetail.class)))
    public ResponseEntity<ProjectResponse> create(@Valid @RequestBody ProjectRequest request, @AuthenticationPrincipal Jwt jwt) {
        ProjectResponse created = projectService.create(request, CurrentUser.actor(jwt));
        return ResponseEntity.created(URI.create("/api/v1/projects/" + created.id())).body(created);
    }

    @GetMapping("/{projectId}")
    @Operation(summary = "Project details (members, Admin)")
    @ApiResponse(responseCode = "200", description = "The project")
    @ApiResponse(responseCode = "404", description = "No such project, or you are not a member",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ProblemDetail.class)))
    public ProjectResponse get(@PathVariable Long projectId, @AuthenticationPrincipal Jwt jwt) {
        return projectService.get(projectId, CurrentUser.actor(jwt));
    }

    @PutMapping("/{projectId}")
    @Operation(summary = "Edit name and description (owner, Admin)")
    @ApiResponse(responseCode = "200", description = "Project updated")
    @ApiResponse(responseCode = "400", description = "Invalid fields, listed in errors[]",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "403", description = "You are a member but not the owner",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "404", description = "No such project, or you are not a member",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ProblemDetail.class)))
    public ProjectResponse update(@PathVariable Long projectId, @Valid @RequestBody ProjectRequest request,
                                  @AuthenticationPrincipal Jwt jwt) {
        return projectService.update(projectId, request, CurrentUser.actor(jwt));
    }

    @DeleteMapping("/{projectId}")
    @Operation(summary = "Delete the project and everything in it (owner, Admin)")
    @ApiResponse(responseCode = "204", description = "Project deleted")
    @ApiResponse(responseCode = "403", description = "You are a member but not the owner",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "404", description = "No such project, or you are not a member",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ProblemDetail.class)))
    public ResponseEntity<Void> delete(@PathVariable Long projectId, @AuthenticationPrincipal Jwt jwt) {
        projectService.delete(projectId, CurrentUser.actor(jwt));
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{projectId}/members")
    @Operation(summary = "List members (members, Admin)")
    @ApiResponse(responseCode = "200", description = "Members, oldest first; the owner is flagged")
    @ApiResponse(responseCode = "404", description = "No such project, or you are not a member",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ProblemDetail.class)))
    public List<MemberResponse> members(@PathVariable Long projectId, @AuthenticationPrincipal Jwt jwt) {
        return projectService.members(projectId, CurrentUser.actor(jwt));
    }

    @PostMapping("/{projectId}/members")
    @Operation(summary = "Add a registered user by email (owner, Admin)")
    @ApiResponse(responseCode = "201", description = "Member added")
    @ApiResponse(responseCode = "400", description = "Invalid email, or the account is disabled",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "403", description = "You are a member but not the owner",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "404", description = "No such project, or no registered user with this email",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "409", description = "Already a member",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ProblemDetail.class)))
    public ResponseEntity<MemberResponse> addMember(@PathVariable Long projectId, @Valid @RequestBody AddMemberRequest request,
                                                    @AuthenticationPrincipal Jwt jwt) {
        MemberResponse member = projectService.addMember(projectId, request.email(), CurrentUser.actor(jwt));
        return ResponseEntity.created(URI.create("/api/v1/projects/" + projectId + "/members")).body(member);
    }

    @DeleteMapping("/{projectId}/members/{userId}")
    @Operation(summary = "Remove a member (owner, Admin)", description = "The owner cannot be removed.")
    @ApiResponse(responseCode = "204", description = "Member removed")
    @ApiResponse(responseCode = "403", description = "You are a member but not the owner",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "404", description = "No such project, or that user is not a member",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "409", description = "The owner cannot be removed",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ProblemDetail.class)))
    public ResponseEntity<Void> removeMember(@PathVariable Long projectId, @PathVariable Long userId,
                                             @AuthenticationPrincipal Jwt jwt) {
        projectService.removeMember(projectId, userId, CurrentUser.actor(jwt));
        return ResponseEntity.noContent().build();
    }
}
