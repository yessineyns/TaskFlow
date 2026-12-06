package com.taskflow.project.dto;

import com.taskflow.user.dto.UserSummary;
import java.time.Instant;

public record ProjectResponse(
        Long id,
        String name,
        String description,
        UserSummary owner,
        long memberCount,
        Instant createdAt,
        Instant updatedAt) {
}
