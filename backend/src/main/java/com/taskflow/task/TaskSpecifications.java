package com.taskflow.task;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.springframework.data.jpa.domain.Specification;

/** Each filter is one small Specification; only the ones the client sent are ANDed together. */
public final class TaskSpecifications {

    private TaskSpecifications() {
    }

    public static Specification<Task> inProject(Long projectId) {
        return (root, query, cb) -> cb.equal(root.get("project").get("id"), projectId);
    }

    public static Specification<Task> assignedTo(Long userId) {
        return (root, query, cb) -> cb.equal(root.get("assignee").get("id"), userId);
    }

    public static Specification<Task> matching(TaskFilter filter, LocalDate today) {
        List<Specification<Task>> specs = new ArrayList<>();
        if (filter.search() != null && !filter.search().isBlank()) {
            specs.add(textContains(filter.search()));
        }
        if (filter.status() != null) {
            specs.add((root, query, cb) -> cb.equal(root.get("status"), filter.status()));
        }
        if (filter.priority() != null) {
            specs.add((root, query, cb) -> cb.equal(root.get("priority"), filter.priority()));
        }
        if (filter.assigneeId() != null) {
            specs.add(assignedTo(filter.assigneeId()));
        }
        if (filter.dueFrom() != null) {
            specs.add((root, query, cb) -> cb.greaterThanOrEqualTo(root.get("dueDate"), filter.dueFrom()));
        }
        if (filter.dueTo() != null) {
            specs.add((root, query, cb) -> cb.lessThanOrEqualTo(root.get("dueDate"), filter.dueTo()));
        }
        if (Boolean.TRUE.equals(filter.overdue())) {
            specs.add(overdue(today));
        }
        return Specification.allOf(specs);
    }

    static Specification<Task> overdue(LocalDate today) {
        return (root, query, cb) -> cb.and(
                cb.lessThan(root.get("dueDate"), today),
                cb.notEqual(root.get("status"), TaskStatus.DONE));
    }

    static Specification<Task> textContains(String text) {
        String pattern = "%" + text.trim().toLowerCase(Locale.ROOT)
                .replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
        return (root, query, cb) -> cb.or(
                cb.like(cb.lower(root.get("title")), pattern, '\\'),
                cb.like(cb.lower(root.get("description")), pattern, '\\'));
    }
}
