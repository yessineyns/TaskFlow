package com.taskflow.dashboard.dto;

import io.swagger.v3.oas.annotations.media.Schema;

/** The signed-in user's own numbers, plus platform totals for Admins. */
public record DashboardResponse(
        @Schema(description = "Tasks assigned to me that are not Done") long myOpenTasks,
        @Schema(description = "Tasks assigned to me that are In Progress") long myInProgress,
        @Schema(description = "My tasks past their due date and not Done") long myOverdue,
        @Schema(description = "My unfinished tasks due today or in the next 6 days") long dueThisWeek,
        @Schema(description = "Projects I am a member of") long myProjects,
        @Schema(description = "Only for Admins; null for everyone else", nullable = true) PlatformTotals platform) {

    public record PlatformTotals(long users, long projects, long tasks) {
    }
}
