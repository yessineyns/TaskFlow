package com.taskflow.demo;

import com.taskflow.project.Project;
import com.taskflow.project.ProjectMember;
import com.taskflow.project.ProjectMemberRepository;
import com.taskflow.project.ProjectRepository;
import com.taskflow.task.Task;
import com.taskflow.task.TaskPriority;
import com.taskflow.task.TaskRepository;
import com.taskflow.task.TaskStatus;
import com.taskflow.user.Role;
import com.taskflow.user.User;
import com.taskflow.user.UserRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Fills an empty installation with believable demo data: a Manager, three Employees, two
 * projects and a mix of tasks (every status and priority, some overdue, some done this week).
 * Only active with the {@code demo} profile, and only once: if the demo Manager already exists,
 * nothing is touched. Due dates are relative to today, so the demo never looks stale.
 */
@Component
@Profile("demo")
@Order(2) // after the AdminSeeder
public class DemoDataSeeder implements ApplicationRunner {

    public static final String PASSWORD = "Demo12345";
    public static final String MANAGER_EMAIL = "olivia@demo.taskflow";

    private static final Logger log = LoggerFactory.getLogger(DemoDataSeeder.class);

    private final UserRepository userRepository;
    private final ProjectRepository projectRepository;
    private final ProjectMemberRepository memberRepository;
    private final TaskRepository taskRepository;
    private final PasswordEncoder passwordEncoder;
    private final Clock clock;

    public DemoDataSeeder(UserRepository userRepository, ProjectRepository projectRepository,
                          ProjectMemberRepository memberRepository, TaskRepository taskRepository,
                          PasswordEncoder passwordEncoder, Clock clock) {
        this.userRepository = userRepository;
        this.projectRepository = projectRepository;
        this.memberRepository = memberRepository;
        this.taskRepository = taskRepository;
        this.passwordEncoder = passwordEncoder;
        this.clock = clock;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (userRepository.existsByEmail(MANAGER_EMAIL)) {
            log.info("Demo data already present; skipping");
            return;
        }
        String hash = passwordEncoder.encode(PASSWORD); // BCrypt is slow on purpose: hash once, reuse
        User olivia = user(MANAGER_EMAIL, hash, "Olivia", "Martin", Role.MANAGER);
        User eve = user("eve@demo.taskflow", hash, "Eve", "Laurent", Role.EMPLOYEE);
        User bob = user("bob@demo.taskflow", hash, "Bob", "Nguyen", Role.EMPLOYEE);
        User sara = user("sara@demo.taskflow", hash, "Sara", "Haddad", Role.EMPLOYEE);

        LocalDate today = LocalDate.now(clock);
        Instant now = clock.instant();

        Project website = project("Website relaunch",
                "New marketing website for the spring campaign: design, content, analytics and launch.",
                olivia, eve, bob, sara);
        task(website, olivia, "Design the new homepage", TaskPriority.HIGH, today.plusDays(3), eve, TaskStatus.IN_PROGRESS, now);
        task(website, olivia, "Write product page copy", TaskPriority.MEDIUM, today.minusDays(2), sara, TaskStatus.TODO, now);
        task(website, eve, "Fix checkout form validation", TaskPriority.CRITICAL, today.plusDays(1), bob, TaskStatus.TODO, now);
        task(website, olivia, "Set up web analytics", TaskPriority.LOW, null, bob, TaskStatus.DONE, now.minus(Duration.ofDays(2)));
        task(website, olivia, "Choose hosting provider", TaskPriority.MEDIUM, today.minusDays(10), olivia, TaskStatus.DONE, now.minus(Duration.ofDays(12)));
        task(website, sara, "Translate pages into French", TaskPriority.MEDIUM, today.plusDays(9), sara, TaskStatus.IN_PROGRESS, now);
        task(website, olivia, "Plan the launch announcement", TaskPriority.HIGH, today.plusDays(5), olivia, TaskStatus.TODO, now);
        task(website, bob, "Optimise images for mobile", TaskPriority.LOW, today.plusDays(6), null, TaskStatus.TODO, now);
        task(website, eve, "Accessibility review", TaskPriority.HIGH, today.minusDays(1), eve, TaskStatus.TODO, now);
        task(website, olivia, "Collect customer testimonials", TaskPriority.LOW, null, sara, TaskStatus.DONE, now.minus(Duration.ofDays(5)));

        Project mobile = project("Mobile app MVP",
                "First version of the TaskFlow mobile app: sign-in, my tasks and notifications.",
                olivia, bob, sara);
        task(mobile, olivia, "Sign-in screen", TaskPriority.HIGH, today.plusDays(4), bob, TaskStatus.IN_PROGRESS, now);
        task(mobile, olivia, "My tasks list", TaskPriority.MEDIUM, today.plusDays(10), sara, TaskStatus.TODO, now);
        task(mobile, bob, "Push notification spike", TaskPriority.LOW, null, bob, TaskStatus.TODO, now);
        task(mobile, olivia, "App store listing", TaskPriority.MEDIUM, today.minusDays(1), olivia, TaskStatus.TODO, now);
        task(mobile, sara, "Crash on logout", TaskPriority.CRITICAL, today.minusDays(3), sara, TaskStatus.IN_PROGRESS, now);
        task(mobile, olivia, "Pick a cross-platform framework", TaskPriority.HIGH, null, olivia, TaskStatus.DONE, now.minus(Duration.ofDays(1)));

        log.info("Created demo data: 4 users (password {}), 2 projects, {} tasks", PASSWORD, taskRepository.count());
    }

    private User user(String email, String hash, String firstName, String lastName, Role role) {
        return userRepository.save(new User(email, hash, firstName, lastName, role));
    }

    private Project project(String name, String description, User owner, User... others) {
        Project project = projectRepository.save(new Project(name, description, owner));
        Instant joined = clock.instant();
        memberRepository.save(new ProjectMember(project, owner, joined));
        for (User member : List.of(others)) {
            if (!member.getId().equals(owner.getId())) {
                memberRepository.save(new ProjectMember(project, member, joined));
            }
        }
        return project;
    }

    /** {@code statusTime} is when a Done task was completed; ignored for other statuses. */
    private void task(Project project, User reporter, String title, TaskPriority priority, LocalDate dueDate,
                      User assignee, TaskStatus status, Instant statusTime) {
        Task task = new Task(project, reporter, title, null, priority, dueDate);
        if (assignee != null) {
            task.assignTo(assignee);
        }
        if (status != TaskStatus.TODO) {
            task.moveTo(status, statusTime);
        }
        taskRepository.save(task);
    }
}
