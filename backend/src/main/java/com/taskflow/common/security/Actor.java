package com.taskflow.common.security;

import com.taskflow.user.Role;

/** The signed-in user as services need them: id and global role, both read from the JWT. */
public record Actor(Long id, Role role) {

    public boolean isAdmin() {
        return role == Role.ADMIN;
    }
}
