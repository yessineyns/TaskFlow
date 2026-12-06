package com.taskflow.task;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

import com.taskflow.common.exception.ResourceNotFoundException;
import com.taskflow.common.security.Actor;
import com.taskflow.project.Project;
import com.taskflow.project.ProjectAccessPolicy;
import com.taskflow.user.Role;
import com.taskflow.user.User;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.util.ReflectionTestUtils;

/** The task permission matrix. Project visibility itself is covered by ProjectAccessPolicyTest. */
@ExtendWith(MockitoExtension.class)
class TaskAccessPolicyTest {

    private static final long TASK_ID = 100L;
    private static final long PROJECT_ID = 10L;
    private static final Actor OWNER = new Actor(1L, Role.MANAGER);
    private static final Actor REPORTER = new Actor(2L, Role.EMPLOYEE);
    private static final Actor ASSIGNEE = new Actor(3L, Role.EMPLOYEE);
    private static final Actor OTHER_MEMBER = new Actor(4L, Role.EMPLOYEE);
    private static final Actor ADMIN = new Actor(5L, Role.ADMIN);

    @Mock
    private TaskRepository taskRepository;
    @Mock
    private ProjectAccessPolicy projectAccessPolicy;

    @InjectMocks
    private TaskAccessPolicy policy;

    private Task task;

    @BeforeEach
    void setUp() {
        Project project = new Project("Apollo", null, user(OWNER.id()));
        ReflectionTestUtils.setField(project, "id", PROJECT_ID);
        task = new Task(project, user(REPORTER.id()), "Write tests", null, TaskPriority.HIGH, null);
        task.assignTo(user(ASSIGNEE.id()));
        when(taskRepository.findDetailedById(TASK_ID)).thenReturn(Optional.of(task));
    }

    @Test
    void reporterOwnerAndAdminCanEdit() {
        assertThat(policy.requireEditable(TASK_ID, REPORTER)).isSameAs(task);
        assertThat(policy.requireEditable(TASK_ID, OWNER)).isSameAs(task);
        assertThat(policy.requireEditable(TASK_ID, ADMIN)).isSameAs(task);
    }

    @Test
    void assigneeAndOtherMembersCannotEdit() {
        assertThatThrownBy(() -> policy.requireEditable(TASK_ID, ASSIGNEE)).isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> policy.requireEditable(TASK_ID, OTHER_MEMBER)).isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void assigneeCanMoveButOtherMembersCannot() {
        assertThat(policy.requireMovable(TASK_ID, ASSIGNEE)).isSameAs(task);
        assertThat(policy.requireMovable(TASK_ID, REPORTER)).isSameAs(task);
        assertThatThrownBy(() -> policy.requireMovable(TASK_ID, OTHER_MEMBER)).isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void onlyOwnerAndAdminCanAssign() {
        assertThat(policy.requireAssignable(TASK_ID, OWNER)).isSameAs(task);
        assertThat(policy.requireAssignable(TASK_ID, ADMIN)).isSameAs(task);
        assertThatThrownBy(() -> policy.requireAssignable(TASK_ID, REPORTER)).isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void nonMembersSeeTheTaskAsNotFound() {
        Actor outsider = new Actor(9L, Role.MANAGER);
        when(projectAccessPolicy.requireViewable(eq(PROJECT_ID), any()))
                .thenThrow(new ResourceNotFoundException("Project", PROJECT_ID));

        assertThatThrownBy(() -> policy.requireViewable(TASK_ID, outsider))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Task 100 was not found");
    }

    private static User user(long id) {
        User user = new User("u" + id + "@example.com", "hash", "U", String.valueOf(id), Role.EMPLOYEE);
        ReflectionTestUtils.setField(user, "id", id);
        return user;
    }
}
