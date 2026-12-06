package com.taskflow.project;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.taskflow.common.exception.ResourceNotFoundException;
import com.taskflow.common.security.Actor;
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

/** Every row of the project permission matrix, without a database. */
@ExtendWith(MockitoExtension.class)
class ProjectAccessPolicyTest {

    private static final long PROJECT_ID = 10L;
    private static final long OWNER_ID = 1L;
    private static final long MEMBER_ID = 2L;
    private static final long OUTSIDER_ID = 3L;
    private static final long ADMIN_ID = 4L;

    @Mock
    private ProjectRepository projectRepository;
    @Mock
    private ProjectMemberRepository memberRepository;

    @InjectMocks
    private ProjectAccessPolicy policy;

    private Project project;

    @BeforeEach
    void setUp() {
        User owner = new User("owner@example.com", "hash", "Olivia", "Owner", Role.MANAGER);
        ReflectionTestUtils.setField(owner, "id", OWNER_ID);
        project = new Project("Apollo", null, owner);
        ReflectionTestUtils.setField(project, "id", PROJECT_ID);
    }

    @Test
    void memberCanView() {
        givenProjectExists();
        when(memberRepository.existsByProjectIdAndUserId(PROJECT_ID, MEMBER_ID)).thenReturn(true);

        assertThat(policy.requireViewable(PROJECT_ID, actor(MEMBER_ID, Role.EMPLOYEE))).isSameAs(project);
    }

    @Test
    void outsiderGets404NotForbidden() {
        givenProjectExists();
        when(memberRepository.existsByProjectIdAndUserId(PROJECT_ID, OUTSIDER_ID)).thenReturn(false);

        assertThatThrownBy(() -> policy.requireViewable(PROJECT_ID, actor(OUTSIDER_ID, Role.MANAGER)))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void adminCanViewWithoutBeingAMember() {
        givenProjectExists();

        assertThat(policy.requireViewable(PROJECT_ID, actor(ADMIN_ID, Role.ADMIN))).isSameAs(project);
        verifyNoInteractions(memberRepository);
    }

    @Test
    void missingProjectIs404() {
        when(projectRepository.findWithOwnerById(PROJECT_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> policy.requireViewable(PROJECT_ID, actor(ADMIN_ID, Role.ADMIN)))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void ownerCanManage() {
        givenProjectExists();
        when(memberRepository.existsByProjectIdAndUserId(PROJECT_ID, OWNER_ID)).thenReturn(true);

        assertThat(policy.requireManageable(PROJECT_ID, actor(OWNER_ID, Role.MANAGER))).isSameAs(project);
    }

    @Test
    void memberWhoIsNotOwnerGets403OnManage() {
        givenProjectExists();
        when(memberRepository.existsByProjectIdAndUserId(PROJECT_ID, MEMBER_ID)).thenReturn(true);

        assertThatThrownBy(() -> policy.requireManageable(PROJECT_ID, actor(MEMBER_ID, Role.MANAGER)))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void outsiderGets404OnManageToo() {
        givenProjectExists();
        when(memberRepository.existsByProjectIdAndUserId(PROJECT_ID, OUTSIDER_ID)).thenReturn(false);

        assertThatThrownBy(() -> policy.requireManageable(PROJECT_ID, actor(OUTSIDER_ID, Role.MANAGER)))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void adminCanManageAnyProject() {
        givenProjectExists();

        assertThat(policy.requireManageable(PROJECT_ID, actor(ADMIN_ID, Role.ADMIN))).isSameAs(project);
    }

    private void givenProjectExists() {
        when(projectRepository.findWithOwnerById(PROJECT_ID)).thenReturn(Optional.of(project));
    }

    private static Actor actor(long id, Role role) {
        return new Actor(id, role);
    }
}
