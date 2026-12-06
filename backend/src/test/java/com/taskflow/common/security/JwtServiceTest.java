package com.taskflow.common.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.taskflow.user.Role;
import com.taskflow.user.User;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.test.util.ReflectionTestUtils;

/**
 * Uses the real encoder and decoder from {@link JwtConfig}: no mocks, so this proves the
 * tokens we issue are accepted by the same validation the API applies to every request.
 */
class JwtServiceTest {

    private static final String SECRET = "unit-test-secret-0123456789abcdef0123";

    private final JwtProperties properties = new JwtProperties(SECRET, Duration.ofMinutes(60), "taskflow");
    private final JwtConfig config = new JwtConfig(properties);

    @Test
    void issuedTokenCarriesUserIdEmailRoleAndExpiry() {
        JwtService service = new JwtService(config.jwtEncoder(), properties, Clock.systemUTC());

        JwtService.IssuedToken token = service.issue(user(7L, Role.MANAGER));
        Jwt decoded = config.jwtDecoder().decode(token.value());

        assertThat(decoded.getSubject()).isEqualTo("7");
        assertThat(decoded.getClaimAsString("email")).isEqualTo("ana@example.com");
        assertThat(decoded.getClaimAsString("role")).isEqualTo("MANAGER");
        assertThat(decoded.getClaimAsString("iss")).isEqualTo("taskflow");
        assertThat(Duration.between(decoded.getIssuedAt(), decoded.getExpiresAt())).isEqualTo(Duration.ofMinutes(60));
        assertThat(token.expiresInSeconds()).isEqualTo(3600);
    }

    @Test
    void tokenSignedWithAnotherKeyIsRejected() {
        JwtConfig otherConfig = new JwtConfig(
                new JwtProperties("another-secret-0123456789abcdef0123456", Duration.ofMinutes(60), "taskflow"));
        JwtService otherService = new JwtService(otherConfig.jwtEncoder(), properties, Clock.systemUTC());

        String forged = otherService.issue(user(7L, Role.ADMIN)).value();

        assertThatThrownBy(() -> config.jwtDecoder().decode(forged)).isInstanceOf(JwtException.class);
    }

    @Test
    void expiredTokenIsRejected() {
        Clock twoHoursAgo = Clock.fixed(Instant.now().minus(Duration.ofHours(2)), ZoneOffset.UTC);
        JwtService service = new JwtService(config.jwtEncoder(), properties, twoHoursAgo);

        String expired = service.issue(user(7L, Role.EMPLOYEE)).value();

        JwtDecoder decoder = config.jwtDecoder();
        assertThatThrownBy(() -> decoder.decode(expired)).isInstanceOf(JwtException.class);
    }

    @Test
    void secretShorterThan32BytesIsRefusedAtStartup() {
        assertThatThrownBy(() -> new JwtProperties("too-short", Duration.ofMinutes(60), "taskflow"))
                .isInstanceOf(IllegalStateException.class);
    }

    private static User user(Long id, Role role) {
        User user = new User("ana@example.com", "hash", "Ana", "Silva", role);
        ReflectionTestUtils.setField(user, "id", id);
        return user;
    }
}
