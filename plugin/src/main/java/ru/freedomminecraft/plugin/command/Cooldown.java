package ru.freedomminecraft.plugin.command;

import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.LongSupplier;

public final class Cooldown {

    private final long periodMillis;
    private final LongSupplier clock;
    private final Map<UUID, Long> lastUse = new HashMap<>();

    public Cooldown(Duration period, LongSupplier clock) {
        if (period.isNegative()) {
            throw new IllegalArgumentException("Кулдаун не может быть отрицательным: " + period);
        }
        this.periodMillis = period.toMillis();
        this.clock = clock;
    }

    public long secondsLeft(UUID player) {
        Long last = lastUse.get(player);
        if (last == null) {
            return 0;
        }
        long leftMillis = last + periodMillis - clock.getAsLong();
        if (leftMillis <= 0) {
            return 0;
        }
        return (leftMillis + 999) / 1000;
    }

    public boolean tryUse(UUID player) {
        if (secondsLeft(player) > 0) {
            return false;
        }
        lastUse.put(player, clock.getAsLong());
        return true;
    }
}
