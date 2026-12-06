package com.taskflow.project.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

/** Invite = add an already registered user by email (no email is sent). */
public record AddMemberRequest(@NotBlank @Email String email) {
}
