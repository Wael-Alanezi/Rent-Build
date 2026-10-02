package com.rentbuild.security;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.stereotype.Service;

@Service
public class LoginAttemptService {

    static final int MAX_FAILURES = 5;
    static final Duration WINDOW = Duration.ofMinutes(15);

    private final Map<String, Deque<Instant>> failures = new ConcurrentHashMap<>();
    private final Clock clock;

    public LoginAttemptService(Clock clock) {
        this.clock = clock;
    }

    public boolean isBlocked(String email, String ip) {
        Deque<Instant> attempts = failures.get(key(email, ip));
        if (attempts == null) {
            return false;
        }
        synchronized (attempts) {
            removeOld(attempts);
            return attempts.size() >= MAX_FAILURES;
        }
    }

    public void recordFailure(String email, String ip) {
        Deque<Instant> attempts = failures.computeIfAbsent(key(email, ip), k -> new ArrayDeque<>());
        synchronized (attempts) {
            removeOld(attempts);
            attempts.addLast(clock.instant());
        }
    }

    public void reset(String email, String ip) {
        failures.remove(key(email, ip));
    }

    private void removeOld(Deque<Instant> attempts) {
        Instant cutoff = clock.instant().minus(WINDOW);
        while (!attempts.isEmpty() && attempts.peekFirst().isBefore(cutoff)) {
            attempts.removeFirst();
        }
    }

    private String key(String email, String ip) {
        return email.toLowerCase() + "|" + ip;
    }
}
