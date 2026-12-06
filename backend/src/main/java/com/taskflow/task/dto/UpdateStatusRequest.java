package com.taskflow.task.dto;

import com.taskflow.task.TaskStatus;
import jakarta.validation.constraints.NotNull;

/** A Kanban move. {@code version} protects against two people moving the same card at once. */
public record UpdateStatusRequest(@NotNull TaskStatus status, @NotNull Long version) {
}
