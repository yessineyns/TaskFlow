package com.taskflow.user.dto;

/** Compact user reference embedded in other resources (project owner, task assignee). */
public record UserSummary(Long id, String email, String firstName, String lastName) {
}
