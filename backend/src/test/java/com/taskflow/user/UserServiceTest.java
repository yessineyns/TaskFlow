package com.taskflow.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.taskflow.common.exception.BadRequestException;
import com.taskflow.common.exception.ConflictException;
import com.taskflow.common.exception.ResourceNotFoundException;
import com.taskflow.user.dto.ChangePasswordRequest;
import com.taskflow.user.dto.UpdateProfileRequest;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.crypto.password.PasswordEncoder;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    private static final Long ADMIN_ID = 1L;
    private static final Long TARGET_ID = 2L;

    @Mock
    private UserRepository userRepository;
    @Mock
    private PasswordEncoder passwordEncoder;

    @InjectMocks
    private UserService userService;

    @Test
    void adminCanChangeAnotherUsersRole() {
        User target = employee();
        when(userRepository.findById(TARGET_ID)).thenReturn(Optional.of(target));

        var response = userService.changeRole(TARGET_ID, Role.MANAGER, ADMIN_ID);

        assertThat(target.getRole()).isEqualTo(Role.MANAGER);
        assertThat(response.role()).isEqualTo(Role.MANAGER);
    }

    @Test
    void adminCannotChangeOwnRole() {
        assertThatThrownBy(() -> userService.changeRole(ADMIN_ID, Role.EMPLOYEE, ADMIN_ID))
                .isInstanceOf(ConflictException.class);

        verify(userRepository, never()).findById(anyLong());
    }

    @Test
    void adminCannotDisableThemselves() {
        assertThatThrownBy(() -> userService.changeStatus(ADMIN_ID, false, ADMIN_ID))
                .isInstanceOf(ConflictException.class);
    }

    @Test
    void disablingAnotherUserMarksTheAccountDisabled() {
        User target = employee();
        when(userRepository.findById(TARGET_ID)).thenReturn(Optional.of(target));

        userService.changeStatus(TARGET_ID, false, ADMIN_ID);

        assertThat(target.isEnabled()).isFalse();
    }

    @Test
    void changingRoleOfUnknownUserIsNotFound() {
        when(userRepository.findById(TARGET_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> userService.changeRole(TARGET_ID, Role.MANAGER, ADMIN_ID))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void updateProfileTrimsNames() {
        User user = employee();
        when(userRepository.findById(TARGET_ID)).thenReturn(Optional.of(user));

        userService.updateProfile(TARGET_ID, new UpdateProfileRequest("  Maria ", " Lopez "));

        assertThat(user.getFirstName()).isEqualTo("Maria");
        assertThat(user.getLastName()).isEqualTo("Lopez");
    }

    @Test
    void changePasswordRequiresTheCurrentPassword() {
        User user = employee();
        when(userRepository.findById(TARGET_ID)).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("wrong", "old-hash")).thenReturn(false);

        assertThatThrownBy(() -> userService.changePassword(TARGET_ID, new ChangePasswordRequest("wrong", "NewPass123")))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("Current password is incorrect");

        verify(passwordEncoder, never()).encode(any());
    }

    @Test
    void changePasswordRejectsReusingTheSamePassword() {
        User user = employee();
        when(userRepository.findById(TARGET_ID)).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("Secret123", "old-hash")).thenReturn(true);

        assertThatThrownBy(() -> userService.changePassword(TARGET_ID, new ChangePasswordRequest("Secret123", "Secret123")))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    void changePasswordStoresTheNewHash() {
        User user = employee();
        when(userRepository.findById(TARGET_ID)).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("Secret123", "old-hash")).thenReturn(true);
        when(passwordEncoder.matches("NewPass123", "old-hash")).thenReturn(false);
        when(passwordEncoder.encode("NewPass123")).thenReturn("new-hash");

        userService.changePassword(TARGET_ID, new ChangePasswordRequest("Secret123", "NewPass123"));

        assertThat(user.getPasswordHash()).isEqualTo("new-hash");
    }

    @Test
    void searchRejectsSortingByAFieldOutsideTheWhitelist() {
        var pageable = PageRequest.of(0, 20, Sort.by("passwordHash"));

        assertThatThrownBy(() -> userService.search(new UserSearchCriteria(null, null, null), pageable))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("passwordHash");
    }

    private static User employee() {
        return new User("bob@example.com", "old-hash", "Bob", "Stone", Role.EMPLOYEE);
    }
}
