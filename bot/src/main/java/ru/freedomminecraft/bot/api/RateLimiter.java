package ru.freedomminecraft.bot.api;

import java.time.Duration;
import java.util.function.LongSupplier;

public final class RateLimiter {

    private final int limit;
    private final long windowMillis;
    private final LongSupplier clock;

    private long windowStart;
    private int used;

    public RateLimiter(int limit, Duration window, LongSupplier clock) {
        this.limit = limit;
        this.windowMillis = window.toMillis();
        this.clock = clock;
        this.windowStart = clock.getAsLong();
    }

    public static RateLimiter perMinute(int limit) {
        return new RateLimiter(limit, Duration.ofMinutes(1), System::currentTimeMillis);
    }

    public synchronized boolean tryAcquire() {
        long now = clock.getAsLong();
        if (now - windowStart >= windowMillis) {
            windowStart = now;
            used = 0;
        }
        if (used >= limit) {
            return false;
        }
        used++;
        return true;
    }
}
