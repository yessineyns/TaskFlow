package com.taskflow.dashboard.dto;

import com.taskflow.task.TaskPriority;
import com.taskflow.task.TaskStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;
import java.util.Map;

/** Health of one project. Every status and priority is always present, with 0 when there are none. */
public record ProjectStatsResponse(
        Long projectId,
        long totalTasks,
        Map<TaskStatus, Long> byStatus,
        Map<TaskPriority, Long> byPriority,
        @Schema(description = "Past their due date and not Done") long overdue,
        @Schema(description = "Not Done and nobody assigned") long unassignedOpen,
        @Schema(description = "Done tasks as a whole percentage of all tasks; 0 when there are no tasks")
        int completionRate,
        @Schema(description = "Tasks moved to Done in the last 7 days") long completedLast7Days,
        @Schema(description = "Every member, busiest first, including members with no open work")
        List<MemberWorkload> workload) {
}
