package com.taskflow.auth.dto;

import com.taskflow.user.dto.UserResponse;

/** Returned by register and login: the access token plus the signed-in user's profile. */
public record AuthResponse(String accessToken, String tokenType, long expiresIn, UserResponse user) {

    public static AuthResponse bearer(String accessToken, long expiresInSeconds, UserResponse user) {
        return new AuthResponse(accessToken, "Bearer", expiresInSeconds, user);
    }
}
