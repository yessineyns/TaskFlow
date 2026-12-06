package com.taskflow.task.dto;

/** {@code assigneeId} null means "unassign". The assignee must be a member of the project. */
public record AssignTaskRequest(Long assigneeId) {
}
