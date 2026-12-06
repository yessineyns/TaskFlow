package com.taskflow.project;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.taskflow.common.exception.BadRequestException;
import com.taskflow.common.exception.ConflictException;
import com.taskflow.common.exception.ResourceNotFoundException;
import com.taskflow.common.security.Actor;
import com.taskflow.project.dto.ProjectRequest;
import com.taskflow.task.TaskRepository;
import com.taskflow.user.Role;
import com.taskflow.user.User;
import com.taskflow.user.UserRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class ProjectServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-06T12:00:00Z");
    private static final long PROJECT_ID = 10L;

    @Mock
    private ProjectRepository projectRepository;
    @Mock
    private ProjectMemberRepository memberRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private ProjectAccessPolicy accessPolicy;
    @Mock
    private TaskRepository taskRepository;

    private ProjectService service;
    private User owner;
    private Project project;
    private final Actor ownerActor = new Actor(1L, Role.MANAGER);

    @BeforeEach
    void setUp() {
        service = new ProjectService(projectRepository, memberRepository, userRepository, accessPolicy, taskRepository,
                Clock.fixed(NOW, ZoneOffset.UTC));
        owner = user(1L, "owner@example.com", Role.MANAGER);
        project = new Project("Apollo", "Moon", owner);
        ReflectionTestUtils.setField(project, "id", PROJECT_ID);
    }

    @Test
    void createMakesTheCreatorOwnerAndFirstMember() {
        when(userRepository.findById(1L)).thenReturn(Optional.of(owner));
        when(projectRepository.save(any(Project.class))).thenAnswer(invocation -> invocation.getArgument(0));

        var response = service.create(new ProjectRequest("  Apollo ", " "), ownerActor);

        ArgumentCaptor<ProjectMember> member = ArgumentCaptor.forClass(ProjectMember.class);
        verify(memberRepository).save(member.capture());
        assertThat(member.getValue().getUser()).isSameAs(owner);
        assertThat(member.getValue().getJoinedAt()).isEqualTo(NOW);
        assertThat(response.name()).isEqualTo("Apollo");
        assertThat(response.description()).isNull();
        assertThat(response.memberCount()).isEqualTo(1);
    }

    @Test
    void addMemberFindsUserByNormalizedEmail() {
        User bob = user(2L, "bob@example.com", Role.EMPLOYEE);
        when(accessPolicy.requireManageable(PROJECT_ID, ownerActor)).thenReturn(project);
        when(userRepository.findByEmail("bob@example.com")).thenReturn(Optional.of(bob));
        when(memberRepository.save(any(ProjectMember.class))).thenAnswer(invocation -> invocation.getArgument(0));

        var response = service.addMember(PROJECT_ID, " Bob@Example.com ", ownerActor);

        assertThat(response.userId()).isEqualTo(2L);
        assertThat(response.owner()).isFalse();
    }

    @Test
    void addMemberRejectsUnknownEmail() {
        when(accessPolicy.requireManageable(PROJECT_ID, ownerActor)).thenReturn(project);
        when(userRepository.findByEmail("ghost@example.com")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.addMember(PROJECT_ID, "ghost@example.com", ownerActor))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void addMemberRejectsDuplicates() {
        User bob = user(2L, "bob@example.com", Role.EMPLOYEE);
        when(accessPolicy.requireManageable(PROJECT_ID, ownerActor)).thenReturn(project);
        when(userRepository.findByEmail("bob@example.com")).thenReturn(Optional.of(bob));
        when(memberRepository.existsByProjectIdAndUserId(PROJECT_ID, 2L)).thenReturn(true);

        assertThatThrownBy(() -> service.addMember(PROJECT_ID, "bob@example.com", ownerActor))
                .isInstanceOf(ConflictException.class);
        verify(memberRepository, never()).save(any());
    }

    @Test
    void addMemberRejectsDisabledAccounts() {
        User bob = user(2L, "bob@example.com", Role.EMPLOYEE);
        bob.setEnabled(false);
        when(accessPolicy.requireManageable(PROJECT_ID, ownerActor)).thenReturn(project);
        when(userRepository.findByEmail("bob@example.com")).thenReturn(Optional.of(bob));

        assertThatThrownBy(() -> service.addMember(PROJECT_ID, "bob@example.com", ownerActor))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    void ownerCannotBeRemoved() {
        when(accessPolicy.requireManageable(PROJECT_ID, ownerActor)).thenReturn(project);

        assertThatThrownBy(() -> service.removeMember(PROJECT_ID, 1L, ownerActor))
                .isInstanceOf(ConflictException.class);
        verify(memberRepository, never()).delete(any());
    }

    @Test
    void removingAMemberUnassignsTheirOpenTasksInThatProject() {
        ProjectMember membership = new ProjectMember(project, user(2L, "bob@example.com", Role.EMPLOYEE), NOW);
        when(accessPolicy.requireManageable(PROJECT_ID, ownerActor)).thenReturn(project);
        when(memberRepository.findByProjectIdAndUserId(PROJECT_ID, 2L)).thenReturn(Optional.of(membership));

        service.removeMember(PROJECT_ID, 2L, ownerActor);

        verify(taskRepository).unassignOpenTasks(PROJECT_ID, 2L);
        verify(memberRepository).delete(membership);
    }

    @Test
    void removingSomeoneWhoIsNotAMemberIs404() {
        when(accessPolicy.requireManageable(PROJECT_ID, ownerActor)).thenReturn(project);
        when(memberRepository.findByProjectIdAndUserId(PROJECT_ID, 7L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.removeMember(PROJECT_ID, 7L, ownerActor))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void updateRequiresManageAccessBeforeChangingAnything() {
        when(accessPolicy.requireManageable(PROJECT_ID, ownerActor)).thenReturn(project);
        when(memberRepository.countByProjectId(PROJECT_ID)).thenReturn(3L);

        var response = service.update(PROJECT_ID, new ProjectRequest("Artemis", "Back to the moon"), ownerActor);

        assertThat(project.getName()).isEqualTo("Artemis");
        assertThat(response.memberCount()).isEqualTo(3);
    }

    private static User user(long id, String email, Role role) {
        User user = new User(email, "hash", "First", "Last", role);
        ReflectionTestUtils.setField(user, "id", id);
        return user;
    }
}
