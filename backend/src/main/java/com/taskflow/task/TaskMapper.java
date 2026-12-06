package com.taskflow.task;

import com.taskflow.task.dto.TaskResponse;
import com.taskflow.user.UserMapper;
import java.time.LocalDate;

public final class TaskMapper {

    private TaskMapper() {
    }

    public static TaskResponse toResponse(Task task, LocalDate today) {
        return new TaskResponse(
                task.getId(),
                task.getProject().getId(),
                task.getTitle(),
                task.getDescription(),
                task.getStatus(),
                task.getPriority(),
                task.getDueDate(),
                task.isOverdue(today),
                task.getAssignee() == null ? null : UserMapper.toSummary(task.getAssignee()),
                UserMapper.toSummary(task.getReporter()),
                task.getCompletedAt(),
                task.getVersion(),
                task.getCreatedAt(),
                task.getUpdatedAt());
    }
}
