package com.rentbuild.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import com.rentbuild.entity.Role;
import com.rentbuild.entity.User;
import com.rentbuild.support.MutableClock;

import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;

class JwtServiceTest {

    private static final String SECRET = "unit-test-secret-0123456789abcdefghijklmnop";

    private final MutableClock clock = new MutableClock(Instant.parse("2026-03-01T09:00:00Z"), ZoneId.of("Asia/Riyadh"));
    private final JwtService jwtService = new JwtService(SECRET, 60, clock);

    @Test
    void tokenRoundTripReturnsUserId() {
        String token = jwtService.generateToken(user(42L));

        assertThat(jwtService.parseUserId(token)).isEqualTo(42L);
    }

    @Test
    void expiredTokenIsRejected() {
        String token = jwtService.generateToken(user(7L));
        clock.advance(Duration.ofMinutes(61));

        assertThatThrownBy(() -> jwtService.parseUserId(token)).isInstanceOf(ExpiredJwtException.class);
    }

    @Test
    void tokenSignedWithAnotherSecretIsRejected() {
        JwtService other = new JwtService("another-secret-0123456789abcdefghijklmnopq", 60, clock);
        String token = other.generateToken(user(7L));

        assertThatThrownBy(() -> jwtService.parseUserId(token)).isInstanceOf(JwtException.class);
    }

    @Test
    void shortSecretIsRefusedAtStartup() {
        assertThatThrownBy(() -> new JwtService("too-short", 60, clock))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("at least 32 bytes");
    }

    private User user(Long id) {
        User user = new User("Test", "t@example.sa", "+966500000000", "hash", Role.RENTER);
        ReflectionTestUtils.setField(user, "id", id);
        return user;
    }
}
