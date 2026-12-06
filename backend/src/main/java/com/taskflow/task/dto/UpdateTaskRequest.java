package com.taskflow.task.dto;

import com.taskflow.task.TaskPriority;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

/**
 * Full edit of a task's details. {@code version} must be the one the client last read;
 * if someone changed the task since, the update is refused with 409.
 * The due date may be in the past here, so overdue tasks can still be edited.
 */
public record UpdateTaskRequest(
        @NotBlank @Size(max = 200) String title,
        @Size(max = 5000) String description,
        @NotNull TaskPriority priority,
        LocalDate dueDate,
        @NotNull Long version) {
}
