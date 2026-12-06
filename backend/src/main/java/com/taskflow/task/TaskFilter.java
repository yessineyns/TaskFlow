package com.taskflow.task;

import java.time.LocalDate;

/**
 * Optional task filters; null means "do not filter on this".
 *
 * @param overdue true = only overdue tasks (due date passed and not Done)
 */
public record TaskFilter(
        String search,
        TaskStatus status,
        TaskPriority priority,
        Long assigneeId,
        LocalDate dueFrom,
        LocalDate dueTo,
        Boolean overdue) {

    public static TaskFilter none() {
        return new TaskFilter(null, null, null, null, null, null, null);
    }
}
