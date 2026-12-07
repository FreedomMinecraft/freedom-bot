package ru.freedomminecraft.bot.link;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class AttemptLimiter {
    public static final int MAX_FAILURES = 5;
    public static final Duration WINDOW = Duration.ofMinutes(10);

    private final Map<UUID, Deque<Instant>> failures = new HashMap<>();
    private final Clock clock;

    public AttemptLimiter(Clock clock) {
        this.clock = clock;
    }

    public synchronized boolean isBlocked(UUID playerId) {
        Deque<Instant> recent = failures.get(playerId);
        if (recent == null) {
            return false;
        }
        forgetOld(recent);
        if (recent.isEmpty()) {
            failures.remove(playerId);
            return false;
        }
        return recent.size() >= MAX_FAILURES;
    }

    public synchronized void recordFailure(UUID playerId) {
        failures.computeIfAbsent(playerId, id -> new ArrayDeque<>()).addLast(clock.instant());
    }

    private void forgetOld(Deque<Instant> recent) {
        Instant border = clock.instant().minus(WINDOW);
        while (!recent.isEmpty() && !recent.peekFirst().isAfter(border)) {
            recent.removeFirst();
        }
    }
}
