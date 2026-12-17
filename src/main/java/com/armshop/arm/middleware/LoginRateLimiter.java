package com.armshop.arm.middleware;

import java.time.Clock;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class LoginRateLimiter {

    private final int maxAttempts;
    private final long windowSeconds;
    private final Clock clock;
    private final Map<String, Window> windows = new ConcurrentHashMap<>();

    private static final class Window {
        private final Instant start;
        private int count;

        private Window(Instant start) {
            this.start = start;
        }
    }

    public LoginRateLimiter(int maxAttempts, long windowSeconds, Clock clock) {
        if (maxAttempts < 1 || windowSeconds < 1) {
            throw new IllegalArgumentException("Rate limit values must be positive");
        }
        this.maxAttempts = maxAttempts;
        this.windowSeconds = windowSeconds;
        this.clock = clock;
    }

    public boolean tryAcquire(String key) {
        Instant now = clock.instant();

        if (windows.size() > 10_000) {
            windows.entrySet().removeIf(entry -> isExpired(entry.getValue(), now));
        }

        Window window = windows.compute(key, (k, existing) ->
                existing == null || isExpired(existing, now) ? new Window(now) : existing);

        synchronized (window) {
            window.count++;
            return window.count <= maxAttempts;
        }
    }

    public long retryAfterSeconds(String key) {
        Window window = windows.get(key);
        if (window == null) {
            return 0;
        }
        long elapsed = clock.instant().getEpochSecond() - window.start.getEpochSecond();
        return Math.max(0, windowSeconds - elapsed);
    }

    private boolean isExpired(Window window, Instant now) {
        return !window.start.plusSeconds(windowSeconds).isAfter(now);
    }
}
