package com.taskflow.task;

import static org.assertj.core.api.Assertions.assertThat;

import com.taskflow.project.Project;
import com.taskflow.user.Role;
import com.taskflow.user.User;
import java.time.Instant;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;

/** Domain rules that live on the entity itself. */
class TaskTest {

    private static final Instant NOW = Instant.parse("2026-12-06T12:00:00Z");
    private static final LocalDate TODAY = LocalDate.parse("2026-12-06");

    @Test
    void enteringDoneSetsCompletedAtAndLeavingClearsIt() {
        Task task = task(null);

        task.moveTo(TaskStatus.DONE, NOW);
        assertThat(task.getCompletedAt()).isEqualTo(NOW);

        task.moveTo(TaskStatus.DONE, NOW.plusSeconds(60));
        assertThat(task.getCompletedAt()).as("moving Done to Done keeps the first time").isEqualTo(NOW);

        task.moveTo(TaskStatus.IN_PROGRESS, NOW.plusSeconds(120));
        assertThat(task.getCompletedAt()).isNull();
    }

    @Test
    void overdueMeansPastDueAndNotDone() {
        assertThat(task(TODAY.minusDays(1)).isOverdue(TODAY)).isTrue();
        assertThat(task(TODAY).isOverdue(TODAY)).as("due today is not overdue yet").isFalse();
        assertThat(task(null).isOverdue(TODAY)).isFalse();

        Task done = task(TODAY.minusDays(1));
        done.moveTo(TaskStatus.DONE, NOW);
        assertThat(done.isOverdue(TODAY)).isFalse();
    }

    @Test
    void editTrimsAndDefaultsPriority() {
        Task task = task(null);

        task.edit("  Ship it ", "  ", null, null);

        assertThat(task.getTitle()).isEqualTo("Ship it");
        assertThat(task.getDescription()).isNull();
        assertThat(task.getPriority()).isEqualTo(TaskPriority.MEDIUM);
    }

    private static Task task(LocalDate dueDate) {
        User owner = new User("o@example.com", "hash", "O", "Owner", Role.MANAGER);
        return new Task(new Project("Apollo", null, owner), owner, "Task", null, TaskPriority.HIGH, dueDate);
    }
}
