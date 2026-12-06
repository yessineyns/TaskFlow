package com.taskflow.task.dto;

import com.taskflow.task.TaskPriority;
import com.taskflow.task.TaskStatus;
import com.taskflow.user.dto.UserSummary;
import java.time.Instant;
import java.time.LocalDate;

public record TaskResponse(
        Long id,
        Long projectId,
        String title,
        String description,
        TaskStatus status,
        TaskPriority priority,
        LocalDate dueDate,
        boolean overdue,
        UserSummary assignee,
        UserSummary reporter,
        Instant completedAt,
        long version,
        Instant createdAt,
        Instant updatedAt) {
}
