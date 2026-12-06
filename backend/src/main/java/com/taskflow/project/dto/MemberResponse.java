package com.taskflow.project.dto;

import com.taskflow.user.Role;
import java.time.Instant;

public record MemberResponse(
        Long userId,
        String email,
        String firstName,
        String lastName,
        Role role,
        boolean owner,
        Instant joinedAt) {
}
