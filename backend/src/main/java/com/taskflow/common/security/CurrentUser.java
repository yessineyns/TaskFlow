package com.taskflow.common.security;

import org.springframework.security.oauth2.jwt.Jwt;

/** Helpers to read the signed-in user from the validated JWT. */
public final class CurrentUser {

    private CurrentUser() {
    }

    public static Long id(Jwt jwt) {
        return Long.valueOf(jwt.getSubject());
    }
}
