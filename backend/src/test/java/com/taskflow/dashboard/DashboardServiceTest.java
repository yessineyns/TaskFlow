package com.taskflow.dashboard;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.taskflow.common.exception.ResourceNotFoundException;
import com.taskflow.common.security.Actor;
import com.taskflow.dashboard.dto.MemberWorkload;
import com.taskflow.project.Project;
import com.taskflow.project.ProjectAccessPolicy;
import com.taskflow.project.ProjectMember;
import com.taskflow.project.ProjectMemberRepository;
import com.taskflow.project.ProjectRepository;
import com.taskflow.task.TaskPriority;
import com.taskflow.task.TaskRepository;
import com.taskflow.task.TaskRepository.AssigneeLoad;
import com.taskflow.task.TaskRepository.Count;
import com.taskflow.task.TaskStatus;
import com.taskflow.user.Role;
import com.taskflow.user.User;
import com.taskflow.user.UserRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class DashboardServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-06T12:00:00Z");
    private static final LocalDate TODAY = LocalDate.parse("2026-12-06");
    private static final long PROJECT_ID = 10L;

    @Mock
    private TaskRepository taskRepository;
    @Mock
    private ProjectMemberRepository memberRepository;
    @Mock
    private ProjectRepository projectRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private ProjectAccessPolicy accessPolicy;

    private DashboardService service;
    private final Actor employee = new Actor(2L, Role.EMPLOYEE);
    private final Actor admin = new Actor(1L, Role.ADMIN);

    @BeforeEach
    void setUp() {
        service = new DashboardService(taskRepository, memberRepository, projectRepository, userRepository,
                accessPolicy, Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    void projectStatsFillMissingStatusesAndPrioritiesWithZero() {
        when(taskRepository.countByStatus(PROJECT_ID))
                .thenReturn(List.of(count(TaskStatus.TODO, 3), count(TaskStatus.DONE, 1)));
        when(taskRepository.countByPriority(PROJECT_ID)).thenReturn(List.of(count(TaskPriority.HIGH, 4)));
        when(memberRepository.findAllWithUserByProjectId(PROJECT_ID)).thenReturn(List.of());

        var stats = service.projectStats(PROJECT_ID, employee);

        assertThat(stats.totalTasks()).isEqualTo(4);
        assertThat(stats.byStatus()).containsExactly(
                entry(TaskStatus.TODO, 3L), entry(TaskStatus.IN_PROGRESS, 0L), entry(TaskStatus.DONE, 1L));
        assertThat(stats.byPriority()).containsExactly(
                entry(TaskPriority.LOW, 0L), entry(TaskPriority.MEDIUM, 0L),
                entry(TaskPriority.HIGH, 4L), entry(TaskPriority.CRITICAL, 0L));
        assertThat(stats.completionRate()).isEqualTo(25);
    }

    @Test
    void projectStatsUseTodayAndTheLastSevenDays() {
        when(taskRepository.countByStatus(PROJECT_ID)).thenReturn(List.of());
        when(taskRepository.countByPriority(PROJECT_ID)).thenReturn(List.of());
        when(taskRepository.countByProjectIdAndDueDateBeforeAndStatusNot(PROJECT_ID, TODAY, TaskStatus.DONE))
                .thenReturn(2L);
        when(taskRepository.countByProjectIdAndAssigneeIsNullAndStatusNot(PROJECT_ID, TaskStatus.DONE))
                .thenReturn(5L);
        when(taskRepository.countByProjectIdAndCompletedAtGreaterThanEqual(PROJECT_ID,
                Instant.parse("2026-11-29T12:00:00Z"))).thenReturn(7L);
        when(memberRepository.findAllWithUserByProjectId(PROJECT_ID)).thenReturn(List.of());

        var stats = service.projectStats(PROJECT_ID, employee);

        assertThat(stats.overdue()).isEqualTo(2);
        assertThat(stats.unassignedOpen()).isEqualTo(5);
        assertThat(stats.completedLast7Days()).isEqualTo(7);
        assertThat(stats.completionRate()).as("no tasks means 0%, not a division by zero").isZero();
    }

    @Test
    void workloadListsEveryMemberBusiestFirst() {
        User alice = user(2L, "Alice");
        User bob = user(3L, "Bob");
        User carol = user(4L, "Carol");
        when(taskRepository.countByStatus(PROJECT_ID)).thenReturn(List.of());
        when(taskRepository.countByPriority(PROJECT_ID)).thenReturn(List.of());
        when(memberRepository.findAllWithUserByProjectId(PROJECT_ID))
                .thenReturn(List.of(member(alice), member(bob), member(carol)));
        when(taskRepository.openWorkloadByAssignee(PROJECT_ID, TODAY))
                .thenReturn(List.of(load(2L, 1, 0, 0), load(4L, 2, 1, 1)));

        List<MemberWorkload> workload = service.projectStats(PROJECT_ID, employee).workload();

        assertThat(workload).extracting(w -> w.user().firstName()).containsExactly("Carol", "Alice", "Bob");
        assertThat(workload.get(0)).extracting(MemberWorkload::todo, MemberWorkload::inProgress,
                MemberWorkload::open, MemberWorkload::overdue).containsExactly(2L, 1L, 3L, 1L);
        assertThat(workload.get(2).open()).as("members with nothing assigned still appear").isZero();
    }

    @Test
    void projectStatsAreRefusedWhenTheProjectIsNotViewable() {
        when(accessPolicy.requireViewable(PROJECT_ID, employee))
                .thenThrow(new ResourceNotFoundException("Project", PROJECT_ID));

        assertThatThrownBy(() -> service.projectStats(PROJECT_ID, employee))
                .isInstanceOf(ResourceNotFoundException.class);
        verifyNoInteractions(taskRepository);
    }

    @Test
    void dashboardCountsMyTasksAndHidesPlatformTotalsFromNonAdmins() {
        when(taskRepository.countByAssigneeIdAndStatusNot(2L, TaskStatus.DONE)).thenReturn(4L);
        when(taskRepository.countByAssigneeIdAndStatus(2L, TaskStatus.IN_PROGRESS)).thenReturn(1L);
        when(taskRepository.countByAssigneeIdAndDueDateBeforeAndStatusNot(2L, TODAY, TaskStatus.DONE)).thenReturn(2L);
        when(taskRepository.countByAssigneeIdAndDueDateBetweenAndStatusNot(
                2L, TODAY, LocalDate.parse("2026-12-12"), TaskStatus.DONE)).thenReturn(3L);
        when(memberRepository.countByUserId(2L)).thenReturn(2L);

        var dashboard = service.dashboard(employee);

        assertThat(dashboard.myOpenTasks()).isEqualTo(4);
        assertThat(dashboard.myInProgress()).isEqualTo(1);
        assertThat(dashboard.myOverdue()).isEqualTo(2);
        assertThat(dashboard.dueThisWeek()).isEqualTo(3);
        assertThat(dashboard.myProjects()).isEqualTo(2);
        assertThat(dashboard.platform()).isNull();
        verifyNoInteractions(userRepository, projectRepository);
    }

    @Test
    void adminsAlsoGetPlatformTotals() {
        when(userRepository.count()).thenReturn(12L);
        when(projectRepository.count()).thenReturn(3L);
        when(taskRepository.count()).thenReturn(40L);

        var platform = service.dashboard(admin).platform();

        assertThat(platform.users()).isEqualTo(12);
        assertThat(platform.projects()).isEqualTo(3);
        assertThat(platform.tasks()).isEqualTo(40);
    }

    @Test
    void percentageRoundsToTheNearestWholeNumber() {
        assertThat(DashboardService.percentage(1, 3)).isEqualTo(33);
        assertThat(DashboardService.percentage(2, 3)).isEqualTo(67);
        assertThat(DashboardService.percentage(0, 0)).isZero();
    }

    private static <K> Map.Entry<K, Long> entry(K key, Long value) {
        return Map.entry(key, value);
    }

    private static <K> Count<K> count(K label, long total) {
        return new Count<>() {
            @Override
            public K getLabel() {
                return label;
            }

            @Override
            public long getTotal() {
                return total;
            }
        };
    }

    private static AssigneeLoad load(long userId, long todo, long inProgress, long overdue) {
        return new AssigneeLoad() {
            @Override
            public Long getUserId() {
                return userId;
            }

            @Override
            public long getTodo() {
                return todo;
            }

            @Override
            public long getInProgress() {
                return inProgress;
            }

            @Override
            public long getOverdue() {
                return overdue;
            }
        };
    }

    private static User user(long id, String firstName) {
        User user = new User("u" + id + "@example.com", "hash", firstName, "Test", Role.EMPLOYEE);
        ReflectionTestUtils.setField(user, "id", id);
        return user;
    }

    private static ProjectMember member(User user) {
        return new ProjectMember(new Project("Apollo", null, user), user, NOW);
    }
}
