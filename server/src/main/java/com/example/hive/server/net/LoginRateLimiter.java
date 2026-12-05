package com.example.hive.server.net;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Limite les tentatives d'authentification échouées par matricule/adresse IP.
 */
public class LoginRateLimiter {

    private static final class AttemptState {
        int failures;
        long lockedUntilMs;
    }

    private final int maxAttempts;
    private final long lockoutMs;
    private final Map<String, AttemptState> states = new ConcurrentHashMap<>();

    public LoginRateLimiter(int maxAttempts, long lockoutMs) {
        this.maxAttempts = maxAttempts;
        this.lockoutMs = lockoutMs;
    }

    public boolean isBlocked(String key) {
        AttemptState state = states.get(key);
        if (state == null) {
            return false;
        }
        synchronized (state) {
            long now = System.currentTimeMillis();
            if (state.lockedUntilMs > now) {
                return true;
            }
            if (state.lockedUntilMs > 0 && state.lockedUntilMs <= now) {
                state.failures = 0;
                state.lockedUntilMs = 0;
            }
            return false;
        }
    }

    public void recordFailure(String key) {
        AttemptState state = states.computeIfAbsent(key, k -> new AttemptState());
        synchronized (state) {
            state.failures++;
            if (state.failures >= maxAttempts) {
                state.lockedUntilMs = System.currentTimeMillis() + lockoutMs;
            }
        }
    }

    public void recordSuccess(String key) {
        states.remove(key);
    }
}
