package com.taskflow.user.dto;

import com.taskflow.common.validation.StrongPassword;
import jakarta.validation.constraints.NotBlank;

public record ChangePasswordRequest(
        @NotBlank String currentPassword,
        @StrongPassword String newPassword) {

    @Override
    public String toString() {
        return "ChangePasswordRequest[***]";
    }
}
