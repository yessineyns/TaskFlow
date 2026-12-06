package com.taskflow.task;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import com.taskflow.common.exception.BadRequestException;
import com.taskflow.common.exception.ConflictException;
import com.taskflow.common.security.Actor;
import com.taskflow.project.Project;
import com.taskflow.project.ProjectAccessPolicy;
import com.taskflow.project.ProjectMemberRepository;
import com.taskflow.task.dto.CreateTaskRequest;
import com.taskflow.task.dto.UpdateTaskRequest;
import com.taskflow.user.Role;
import com.taskflow.user.User;
import com.taskflow.user.UserRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class TaskServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-06T12:00:00Z");
    private static final long PROJECT_ID = 10L;
    private static final long TASK_ID = 100L;

    @Mock
    private TaskRepository taskRepository;
    @Mock
    private ProjectMemberRepository memberRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private ProjectAccessPolicy projectAccessPolicy;
    @Mock
    private TaskAccessPolicy taskAccessPolicy;

    private TaskService service;
    private Project project;
    private User reporter;
    private final Actor actor = new Actor(2L, Role.EMPLOYEE);

    @BeforeEach
    void setUp() {
        service = new TaskService(taskRepository, memberRepository, userRepository, projectAccessPolicy,
                taskAccessPolicy, Clock.fixed(NOW, ZoneOffset.UTC));
        project = new Project("Apollo", null, user(1L));
        ReflectionTestUtils.setField(project, "id", PROJECT_ID);
        reporter = user(2L);
    }

    @Test
    void createMakesTheCallerReporterAndStartsInTodo() {
        when(projectAccessPolicy.requireViewable(PROJECT_ID, actor)).thenReturn(project);
        when(userRepository.findById(2L)).thenReturn(Optional.of(reporter));
        when(taskRepository.save(any(Task.class))).thenAnswer(invocation -> invocation.getArgument(0));

        var response = service.create(PROJECT_ID,
                new CreateTaskRequest("Write docs", null, null, LocalDate.parse("2026-12-10"), null), actor);

        assertThat(response.reporter().id()).isEqualTo(2L);
        assertThat(response.status()).isEqualTo(TaskStatus.TODO);
        assertThat(response.priority()).isEqualTo(TaskPriority.MEDIUM);
        assertThat(response.assignee()).isNull();
    }

    @Test
    void createRefusesAnAssigneeWhoIsNotAMember() {
        when(projectAccessPolicy.requireViewable(PROJECT_ID, actor)).thenReturn(project);
        when(userRepository.findById(2L)).thenReturn(Optional.of(reporter));
        when(memberRepository.existsByProjectIdAndUserId(PROJECT_ID, 7L)).thenReturn(false);

        assertThatThrownBy(() -> service.create(PROJECT_ID,
                new CreateTaskRequest("Write docs", null, TaskPriority.LOW, null, 7L), actor))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("The assignee must be a member of this project");
    }

    @Test
    void movingToDoneRecordsCompletionTime() {
        Task task = task();
        when(taskAccessPolicy.requireMovable(TASK_ID, actor)).thenReturn(task);

        var response = service.changeStatus(TASK_ID, TaskStatus.DONE, 0, actor);

        assertThat(response.status()).isEqualTo(TaskStatus.DONE);
        assertThat(response.completedAt()).isEqualTo(NOW);
    }

    @Test
    void staleVersionIsRefusedBeforeAnythingChanges() {
        Task task = task();
        ReflectionTestUtils.setField(task, "version", 3L);
        when(taskAccessPolicy.requireMovable(TASK_ID, actor)).thenReturn(task);

        assertThatThrownBy(() -> service.changeStatus(TASK_ID, TaskStatus.DONE, 2, actor))
                .isInstanceOf(ConflictException.class);
        assertThat(task.getStatus()).isEqualTo(TaskStatus.TODO);
    }

    @Test
    void staleVersionIsRefusedOnEditToo() {
        Task task = task();
        ReflectionTestUtils.setField(task, "version", 5L);
        when(taskAccessPolicy.requireEditable(TASK_ID, actor)).thenReturn(task);

        assertThatThrownBy(() -> service.update(TASK_ID,
                new UpdateTaskRequest("New title", null, TaskPriority.HIGH, null, 4L), actor))
                .isInstanceOf(ConflictException.class);
        assertThat(task.getTitle()).isEqualTo("Task");
    }

    @Test
    void assigningANonMemberIsRefused() {
        when(taskAccessPolicy.requireAssignable(TASK_ID, actor)).thenReturn(task());
        when(memberRepository.existsByProjectIdAndUserId(PROJECT_ID, 7L)).thenReturn(false);

        assertThatThrownBy(() -> service.assign(TASK_ID, 7L, actor)).isInstanceOf(BadRequestException.class);
    }

    @Test
    void assigningNullUnassigns() {
        Task task = task();
        task.assignTo(user(3L));
        when(taskAccessPolicy.requireAssignable(TASK_ID, actor)).thenReturn(task);

        var response = service.assign(TASK_ID, null, actor);

        assertThat(response.assignee()).isNull();
    }

    private Task task() {
        Task task = new Task(project, reporter, "Task", null, TaskPriority.MEDIUM, null);
        ReflectionTestUtils.setField(task, "id", TASK_ID);
        return task;
    }

    private static User user(long id) {
        User user = new User("u" + id + "@example.com", "hash", "U", String.valueOf(id), Role.EMPLOYEE);
        ReflectionTestUtils.setField(user, "id", id);
        return user;
    }
}
