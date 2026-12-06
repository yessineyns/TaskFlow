package com.taskflow.user.dto;

import com.taskflow.user.Role;
import java.time.Instant;

/** Public view of a user. Never contains the password hash. */
public record UserResponse(
        Long id,
        String email,
        String firstName,
        String lastName,
        Role role,
        boolean enabled,
        Instant createdAt) {
}
