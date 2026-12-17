package com.armshop.arm.middleware;

import com.armshop.arm.support.MutableClock;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;

class LoginRateLimiterTest {

    @Test
    void blocksAfterLimitAndResetsAfterWindow() {
        MutableClock clock = new MutableClock(Instant.parse("2026-12-01T10:00:00Z"));
        LoginRateLimiter limiter = new LoginRateLimiter(3, 60, clock);

        assertTrue(limiter.tryAcquire("1.2.3.4"));
        assertTrue(limiter.tryAcquire("1.2.3.4"));
        assertTrue(limiter.tryAcquire("1.2.3.4"));
        assertFalse(limiter.tryAcquire("1.2.3.4"));

        assertTrue(limiter.tryAcquire("5.6.7.8"));

        clock.advance(Duration.ofSeconds(61));
        assertTrue(limiter.tryAcquire("1.2.3.4"));
    }
}
