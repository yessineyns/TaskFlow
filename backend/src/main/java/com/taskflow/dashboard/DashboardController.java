package com.taskflow.dashboard;

import com.taskflow.common.security.CurrentUser;
import com.taskflow.dashboard.dto.DashboardResponse;
import com.taskflow.dashboard.dto.ProjectStatsResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ProblemDetail;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
@Tag(name = "Dashboard", description = "Statistics for me and for a project")
@SecurityRequirement(name = "bearerAuth")
@ApiResponse(responseCode = "401", description = "Missing, invalid or expired access token",
        content = @Content(mediaType = DashboardController.PROBLEM_JSON, schema = @Schema(implementation = ProblemDetail.class)))
public class DashboardController {

    static final String PROBLEM_JSON = "application/problem+json";

    private final DashboardService dashboardService;

    public DashboardController(DashboardService dashboardService) {
        this.dashboardService = dashboardService;
    }

    @GetMapping("/dashboard")
    @Operation(summary = "My dashboard (any signed-in user)",
            description = "My open, in-progress, overdue and due-this-week tasks and my project count. "
                    + "Admins also get platform-wide totals in `platform`.")
    @ApiResponse(responseCode = "200", description = "My numbers")
    public DashboardResponse dashboard(@AuthenticationPrincipal Jwt jwt) {
        return dashboardService.dashboard(CurrentUser.actor(jwt));
    }

    @GetMapping("/projects/{projectId}/stats")
    @Operation(summary = "Project statistics (members, Admin)",
            description = "Counts by status and priority, overdue and unassigned work, completion rate, "
                    + "tasks completed in the last 7 days, and each member's open workload.")
    @ApiResponse(responseCode = "200", description = "The project's statistics")
    @ApiResponse(responseCode = "404", description = "No such project, or you are not a member",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ProblemDetail.class)))
    public ProjectStatsResponse projectStats(@PathVariable Long projectId, @AuthenticationPrincipal Jwt jwt) {
        return dashboardService.projectStats(projectId, CurrentUser.actor(jwt));
    }
}
