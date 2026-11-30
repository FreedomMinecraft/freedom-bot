package ru.freedomminecraft.bot.api;

import java.time.Duration;
import java.util.concurrent.atomic.AtomicLong;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class RateLimiterTest {

    private AtomicLong now;
    private RateLimiter limiter;

    @BeforeEach
    void setUp() {
        now = new AtomicLong(0);
        limiter = new RateLimiter(3, Duration.ofSeconds(60), now::get);
    }

    @Test
    void allowsRequestsWithinLimit() {
        assertTrue(limiter.tryAcquire());
        assertTrue(limiter.tryAcquire());
        assertTrue(limiter.tryAcquire());
    }

    @Test
    void rejectsRequestOverLimit() {
        limiter.tryAcquire();
        limiter.tryAcquire();
        limiter.tryAcquire();

        assertFalse(limiter.tryAcquire());
    }

    @Test
    void allowsAgainInNextWindow() {
        limiter.tryAcquire();
        limiter.tryAcquire();
        limiter.tryAcquire();

        now.addAndGet(60_000);

        assertTrue(limiter.tryAcquire());
    }

    @Test
    void stillRejectsBeforeWindowEnds() {
        limiter.tryAcquire();
        limiter.tryAcquire();
        limiter.tryAcquire();

        now.addAndGet(59_999);

        assertFalse(limiter.tryAcquire());
    }
}
