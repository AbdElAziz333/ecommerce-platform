package com.aziz.gateway.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.aziz.gateway.config.JwtProperties;
import com.aziz.gateway.config.JwtProperties.Token;
import io.jsonwebtoken.Claims;
import java.time.Duration;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class JwtServiceTest {
    private static final String SECRET = "test-secret-test-secret-test-secret-1234";

    private static JwtService service(String secret, Duration accessTtl, Duration refreshTtl) {
        return new JwtService(new JwtProperties(secret,
                new Token("access_token", accessTtl, false),
                new Token("refresh_token", refreshTtl, false)));
    }

    private final JwtService jwt = service(SECRET, Duration.ofMinutes(15), Duration.ofDays(7));

    @Test
    void accessToken_roundTrip_containsSubjectAndRole() {
        String token = jwt.generateAccessToken(42L, "ROLE_ADMIN");

        Optional<Claims> claims = jwt.parseAccessToken(token);

        assertThat(claims).isPresent();
        assertThat(claims.get().getSubject()).isEqualTo("42");
        assertThat(claims.get().get("role", String.class)).isEqualTo("ROLE_ADMIN");
        assertThat(claims.get().getExpiration()).isAfter(claims.get().getIssuedAt());
    }

    @Test
    void refreshToken_roundTrip_containsJti() {
        String token = jwt.generateRefreshToken(7L, "jti-123");

        Optional<Claims> claims = jwt.parseRefreshToken(token);

        assertThat(claims).isPresent();
        assertThat(claims.get().getSubject()).isEqualTo("7");
        assertThat(claims.get().getId()).isEqualTo("jti-123");
    }

    @Test
    void accessToken_isRejectedAsRefreshToken_andViceVersa() {
        String access = jwt.generateAccessToken(1L, "ROLE_CUSTOMER");
        String refresh = jwt.generateRefreshToken(1L, "jti");

        assertThat(jwt.parseRefreshToken(access)).isEmpty();
        assertThat(jwt.parseAccessToken(refresh)).isEmpty();
    }

    @Test
    void nullBlankAndGarbageTokens_returnEmpty() {
        assertThat(jwt.parseAccessToken(null)).isEmpty();
        assertThat(jwt.parseAccessToken("")).isEmpty();
        assertThat(jwt.parseAccessToken("   ")).isEmpty();
        assertThat(jwt.parseAccessToken("not-a-jwt")).isEmpty();
        assertThat(jwt.parseRefreshToken("a.b.c")).isEmpty();
    }

    @Test
    void tokenSignedWithAnotherKey_returnsEmpty() {
        JwtService other = service("another-secret-another-secret-another-1", Duration.ofMinutes(15), Duration.ofDays(7));

        assertThat(jwt.parseAccessToken(other.generateAccessToken(1L, "ROLE_CUSTOMER"))).isEmpty();
    }

    @Test
    void expiredTokens_returnEmpty() {
        JwtService expired = service(SECRET, Duration.ofSeconds(-10), Duration.ofSeconds(-10));

        assertThat(expired.parseAccessToken(expired.generateAccessToken(1L, "ROLE_CUSTOMER"))).isEmpty();
        assertThat(expired.parseRefreshToken(expired.generateRefreshToken(1L, "jti"))).isEmpty();
    }
}
