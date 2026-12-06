package com.taskflow.dashboard;

import com.taskflow.common.security.Actor;
import com.taskflow.dashboard.dto.DashboardResponse;
import com.taskflow.dashboard.dto.DashboardResponse.PlatformTotals;
import com.taskflow.dashboard.dto.MemberWorkload;
import com.taskflow.dashboard.dto.ProjectStatsResponse;
import com.taskflow.project.ProjectAccessPolicy;
import com.taskflow.project.ProjectMember;
import com.taskflow.project.ProjectMemberRepository;
import com.taskflow.project.ProjectRepository;
import com.taskflow.task.TaskPriority;
import com.taskflow.task.TaskRepository;
import com.taskflow.task.TaskRepository.AssigneeLoad;
import com.taskflow.task.TaskRepository.Count;
import com.taskflow.task.TaskStatus;
import com.taskflow.user.User;
import com.taskflow.user.UserMapper;
import com.taskflow.user.UserRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Read-only statistics. Every number is a COUNT or SUM computed by the database, so the cost
 * stays flat however many tasks a project has. Nothing is cached: the queries are cheap and
 * the numbers are always current.
 */
@Service
@Transactional(readOnly = true)
public class DashboardService {

    static final Duration RECENT = Duration.ofDays(7);
    static final int WEEK_DAYS = 7;

    private final TaskRepository taskRepository;
    private final ProjectMemberRepository memberRepository;
    private final ProjectRepository projectRepository;
    private final UserRepository userRepository;
    private final ProjectAccessPolicy accessPolicy;
    private final Clock clock;

    public DashboardService(TaskRepository taskRepository, ProjectMemberRepository memberRepository,
                            ProjectRepository projectRepository, UserRepository userRepository,
                            ProjectAccessPolicy accessPolicy, Clock clock) {
        this.taskRepository = taskRepository;
        this.memberRepository = memberRepository;
        this.projectRepository = projectRepository;
        this.userRepository = userRepository;
        this.accessPolicy = accessPolicy;
        this.clock = clock;
    }

    public ProjectStatsResponse projectStats(Long projectId, Actor actor) {
        accessPolicy.requireViewable(projectId, actor);
        Instant now = clock.instant();
        LocalDate today = LocalDate.now(clock);

        Map<TaskStatus, Long> byStatus = fill(TaskStatus.class, taskRepository.countByStatus(projectId));
        Map<TaskPriority, Long> byPriority = fill(TaskPriority.class, taskRepository.countByPriority(projectId));
        long total = byStatus.values().stream().mapToLong(Long::longValue).sum();

        return new ProjectStatsResponse(
                projectId,
                total,
                byStatus,
                byPriority,
                taskRepository.countByProjectIdAndDueDateBeforeAndStatusNot(projectId, today, TaskStatus.DONE),
                taskRepository.countByProjectIdAndAssigneeIsNullAndStatusNot(projectId, TaskStatus.DONE),
                percentage(byStatus.get(TaskStatus.DONE), total),
                taskRepository.countByProjectIdAndCompletedAtGreaterThanEqual(projectId, now.minus(RECENT)),
                workload(projectId, today));
    }

    public DashboardResponse dashboard(Actor actor) {
        Long me = actor.id();
        LocalDate today = LocalDate.now(clock);
        PlatformTotals platform = actor.isAdmin()
                ? new PlatformTotals(userRepository.count(), projectRepository.count(), taskRepository.count())
                : null;
        return new DashboardResponse(
                taskRepository.countByAssigneeIdAndStatusNot(me, TaskStatus.DONE),
                taskRepository.countByAssigneeIdAndStatus(me, TaskStatus.IN_PROGRESS),
                taskRepository.countByAssigneeIdAndDueDateBeforeAndStatusNot(me, today, TaskStatus.DONE),
                taskRepository.countByAssigneeIdAndDueDateBetweenAndStatusNot(
                        me, today, today.plusDays(WEEK_DAYS - 1), TaskStatus.DONE),
                memberRepository.countByUserId(me),
                platform);
    }

    /** Every member appears, even with nothing assigned, so the UI can show who has capacity. */
    private List<MemberWorkload> workload(Long projectId, LocalDate today) {
        Map<Long, AssigneeLoad> loads = taskRepository.openWorkloadByAssignee(projectId, today).stream()
                .collect(Collectors.toMap(AssigneeLoad::getUserId, Function.identity()));
        return memberRepository.findAllWithUserByProjectId(projectId).stream()
                .map(ProjectMember::getUser)
                .map(user -> toWorkload(user, loads.get(user.getId())))
                .sorted(Comparator.comparingLong(MemberWorkload::open).reversed()
                        .thenComparing(w -> w.user().firstName(), String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    private static MemberWorkload toWorkload(User user, AssigneeLoad load) {
        return load == null
                ? MemberWorkload.of(UserMapper.toSummary(user), 0, 0, 0)
                : MemberWorkload.of(UserMapper.toSummary(user), load.getTodo(), load.getInProgress(), load.getOverdue());
    }

    /** Turns grouped rows into a map with every enum constant, in declaration order, defaulting to 0. */
    private static <E extends Enum<E>> Map<E, Long> fill(Class<E> type, List<Count<E>> rows) {
        Map<E, Long> counts = new EnumMap<>(type);
        for (E constant : type.getEnumConstants()) {
            counts.put(constant, 0L);
        }
        rows.forEach(row -> counts.put(row.getLabel(), row.getTotal()));
        return counts;
    }

    static int percentage(long part, long whole) {
        return whole == 0 ? 0 : (int) Math.round(part * 100.0 / whole);
    }
}
