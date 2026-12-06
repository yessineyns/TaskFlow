package com.taskflow.user;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * The first Admin account, created at startup if it does not exist yet.
 * Leave email or password empty to skip seeding.
 */
@ConfigurationProperties(prefix = "taskflow.admin")
public record AdminProperties(String email, String password, String firstName, String lastName) {

    public boolean isConfigured() {
        return email != null && !email.isBlank() && password != null && !password.isBlank();
    }
}
