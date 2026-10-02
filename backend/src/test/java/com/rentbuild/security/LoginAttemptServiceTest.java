package com.rentbuild.security;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;

import org.junit.jupiter.api.Test;

import com.rentbuild.support.MutableClock;

class LoginAttemptServiceTest {

    private final MutableClock clock = new MutableClock(Instant.parse("2026-03-01T09:00:00Z"), ZoneId.of("Asia/Riyadh"));
    private final LoginAttemptService service = new LoginAttemptService(clock);

    @Test
    void blocksAfterFiveFailures() {
        for (int i = 0; i < 4; i++) {
            service.recordFailure("a@b.sa", "1.1.1.1");
        }
        assertThat(service.isBlocked("a@b.sa", "1.1.1.1")).isFalse();

        service.recordFailure("A@B.sa", "1.1.1.1");

        assertThat(service.isBlocked("a@b.sa", "1.1.1.1")).isTrue();
    }

    @Test
    void otherIpIsNotBlocked() {
        for (int i = 0; i < 5; i++) {
            service.recordFailure("a@b.sa", "1.1.1.1");
        }

        assertThat(service.isBlocked("a@b.sa", "2.2.2.2")).isFalse();
    }

    @Test
    void failuresExpireAfterFifteenMinutes() {
        for (int i = 0; i < 5; i++) {
            service.recordFailure("a@b.sa", "1.1.1.1");
        }
        clock.advance(Duration.ofMinutes(16));

        assertThat(service.isBlocked("a@b.sa", "1.1.1.1")).isFalse();
    }

    @Test
    void resetClearsFailures() {
        for (int i = 0; i < 5; i++) {
            service.recordFailure("a@b.sa", "1.1.1.1");
        }
        service.reset("a@b.sa", "1.1.1.1");

        assertThat(service.isBlocked("a@b.sa", "1.1.1.1")).isFalse();
    }
}
