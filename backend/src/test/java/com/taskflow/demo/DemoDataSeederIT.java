package com.taskflow.demo;

import static org.assertj.core.api.Assertions.assertThat;

import com.taskflow.project.ProjectRepository;
import com.taskflow.support.TestcontainersConfiguration;
import com.taskflow.task.TaskRepository;
import com.taskflow.task.TaskStatus;
import com.taskflow.user.Role;
import com.taskflow.user.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;

/** The demo profile seeds a usable dataset once, and a restart does not duplicate it. */
@SpringBootTest
@ActiveProfiles({"test", "demo"})
@Import(TestcontainersConfiguration.class)
class DemoDataSeederIT {

    @Autowired
    private DemoDataSeeder seeder;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private ProjectRepository projectRepository;
    @Autowired
    private TaskRepository taskRepository;
    @Autowired
    private PasswordEncoder passwordEncoder;

    @Test
    void seedsUsersProjectsAndTasksOnStartup() {
        var olivia = userRepository.findByEmail(DemoDataSeeder.MANAGER_EMAIL).orElseThrow();
        assertThat(olivia.getRole()).isEqualTo(Role.MANAGER);
        assertThat(passwordEncoder.matches(DemoDataSeeder.PASSWORD, olivia.getPasswordHash())).isTrue();
        assertThat(userRepository.findByEmail("eve@demo.taskflow")).isPresent();

        assertThat(projectRepository.count()).isEqualTo(2);
        assertThat(taskRepository.count()).isEqualTo(16);
        assertThat(taskRepository.findAll()).extracting(t -> t.getStatus())
                .contains(TaskStatus.TODO, TaskStatus.IN_PROGRESS, TaskStatus.DONE);
        assertThat(taskRepository.findAll()).filteredOn(t -> t.getStatus() == TaskStatus.DONE)
                .allSatisfy(t -> assertThat(t.getCompletedAt()).isNotNull());
    }

    @Test
    void runningAgainChangesNothing() {
        long tasks = taskRepository.count();
        long users = userRepository.count();

        seeder.run(new DefaultApplicationArguments());

        assertThat(taskRepository.count()).isEqualTo(tasks);
        assertThat(userRepository.count()).isEqualTo(users);
    }
}
