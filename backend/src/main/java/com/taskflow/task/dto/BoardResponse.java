package com.taskflow.task.dto;

import com.taskflow.task.TaskStatus;
import java.util.List;

/** The Kanban board: always three columns, in To Do, In Progress, Done order. */
public record BoardResponse(Long projectId, List<Column> columns) {

    public record Column(TaskStatus status, List<TaskResponse> tasks) {
    }
}
