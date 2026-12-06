package com.taskflow.user;

import com.taskflow.common.exception.BadRequestException;
import com.taskflow.common.exception.ConflictException;
import com.taskflow.common.exception.ResourceNotFoundException;
import com.taskflow.common.web.PageResponse;
import com.taskflow.common.web.SortableFields;
import com.taskflow.user.dto.ChangePasswordRequest;
import com.taskflow.user.dto.UpdateProfileRequest;
import com.taskflow.user.dto.UserResponse;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * User administration (Admin only, enforced in the controller) and self-service profile changes.
 */
@Service
public class UserService {

    static final SortableFields SORTABLE = SortableFields.of("email", "firstName", "lastName", "role", "createdAt");

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public UserService(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional(readOnly = true)
    public PageResponse<UserResponse> search(UserSearchCriteria criteria, Pageable pageable) {
        return PageResponse.from(
                userRepository.findAll(UserSpecifications.matching(criteria), SORTABLE.validate(pageable)),
                UserMapper::toResponse);
    }

    @Transactional(readOnly = true)
    public UserResponse get(Long id) {
        return UserMapper.toResponse(find(id));
    }

    /**
     * Admins cannot change their own role. Since only Admins can change roles, this guarantees
     * the platform always keeps at least one Admin.
     */
    @Transactional
    public UserResponse changeRole(Long targetId, Role role, Long actingUserId) {
        if (targetId.equals(actingUserId)) {
            throw new ConflictException("You cannot change your own role");
        }
        User user = find(targetId);
        user.changeRole(role);
        return UserMapper.toResponse(user);
    }

    /** Same safeguard as roles: an Admin cannot lock themselves out. */
    @Transactional
    public UserResponse changeStatus(Long targetId, boolean enabled, Long actingUserId) {
        if (targetId.equals(actingUserId)) {
            throw new ConflictException("You cannot enable or disable your own account");
        }
        User user = find(targetId);
        user.setEnabled(enabled);
        return UserMapper.toResponse(user);
    }

    @Transactional
    public UserResponse updateProfile(Long userId, UpdateProfileRequest request) {
        User user = find(userId);
        user.updateName(request.firstName(), request.lastName());
        return UserMapper.toResponse(user);
    }

    @Transactional
    public void changePassword(Long userId, ChangePasswordRequest request) {
        User user = find(userId);
        if (!passwordEncoder.matches(request.currentPassword(), user.getPasswordHash())) {
            throw new BadRequestException("Current password is incorrect");
        }
        if (passwordEncoder.matches(request.newPassword(), user.getPasswordHash())) {
            throw new BadRequestException("New password must be different from the current one");
        }
        user.changePasswordHash(passwordEncoder.encode(request.newPassword()));
    }

    private User find(Long id) {
        return userRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("User", id));
    }
}
