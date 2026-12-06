package com.taskflow.common.security;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * JWT settings. The secret must come from the environment (JWT_SECRET) outside development.
 */
@ConfigurationProperties(prefix = "taskflow.security.jwt")
public record JwtProperties(String secret, Duration expiration, String issuer) {

    /** HS256 needs a key of at least 256 bits. */
    private static final int MIN_SECRET_BYTES = 32;

    public JwtProperties {
        if (secret == null || secret.getBytes(StandardCharsets.UTF_8).length < MIN_SECRET_BYTES) {
            throw new IllegalStateException(
                    "taskflow.security.jwt.secret (JWT_SECRET) must be set and at least 32 bytes long");
        }
        if (expiration == null) {
            expiration = Duration.ofMinutes(60);
        }
        if (issuer == null || issuer.isBlank()) {
            issuer = "taskflow";
        }
    }
}
