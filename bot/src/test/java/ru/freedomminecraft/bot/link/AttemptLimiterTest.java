package ru.freedomminecraft.bot.link;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import ru.freedomminecraft.bot.testutil.MutableClock;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AttemptLimiterTest {
    private static final UUID STEVE = UUID.fromString("8667ba71-b85a-4004-af54-457a9734eed7");
    private static final UUID ALEX = UUID.fromString("ec561538-f3fd-461d-aff5-086b22154bce");

    private MutableClock clock;
    private AttemptLimiter limiter;

    @BeforeEach
    void setUp() {
        clock = new MutableClock(Instant.parse("2026-12-07T18:00:00Z"));
        limiter = new AttemptLimiter(clock);
    }

    private void fail(UUID playerId, int times) {
        for (int i = 0; i < times; i++) {
            limiter.recordFailure(playerId);
        }
    }

    @Test
    void newPlayerIsNotBlocked() {
        assertFalse(limiter.isBlocked(STEVE));
    }

    @Test
    void fourFailuresAreAllowed() {
        fail(STEVE, AttemptLimiter.MAX_FAILURES - 1);
        assertFalse(limiter.isBlocked(STEVE));
    }

    @Test
    void fiveFailuresBlock() {
        fail(STEVE, AttemptLimiter.MAX_FAILURES);
        assertTrue(limiter.isBlocked(STEVE));
    }

    @Test
    void blockEndsAfterWindow() {
        fail(STEVE, AttemptLimiter.MAX_FAILURES);

        clock.advance(AttemptLimiter.WINDOW.minusSeconds(1));
        assertTrue(limiter.isBlocked(STEVE));

        clock.advance(Duration.ofSeconds(1));
        assertFalse(limiter.isBlocked(STEVE));
    }

    @Test
    void oldFailuresDoNotCount() {
        fail(STEVE, AttemptLimiter.MAX_FAILURES - 1);
        clock.advance(Duration.ofMinutes(6));
        fail(STEVE, 1);
        assertTrue(limiter.isBlocked(STEVE));

        clock.advance(Duration.ofMinutes(5)); // первые четыре старше 10 минут
        assertFalse(limiter.isBlocked(STEVE));
    }

    @Test
    void playersAreCountedSeparately() {
        fail(STEVE, AttemptLimiter.MAX_FAILURES);
        assertFalse(limiter.isBlocked(ALEX));
    }
}
