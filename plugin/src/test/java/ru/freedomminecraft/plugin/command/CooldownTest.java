package ru.freedomminecraft.plugin.command;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.Duration;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class CooldownTest {

    private static final UUID ALEX = UUID.randomUUID();
    private static final UUID STEVE = UUID.randomUUID();

    /** Поддельные часы: время двигаем вручную. */
    private long now;
    private Cooldown cooldown;

    @BeforeEach
    void setUp() {
        now = 1_000_000;
        cooldown = new Cooldown(Duration.ofSeconds(10), () -> now);
    }

    @Test
    void firstUseIsAllowed() {
        assertTrue(cooldown.tryUse(ALEX));
    }

    @Test
    void secondUseTooEarlyIsRejected() {
        cooldown.tryUse(ALEX);
        now += 3_000;
        assertFalse(cooldown.tryUse(ALEX));
        assertEquals(7, cooldown.secondsLeft(ALEX));
    }

    @Test
    void secondsAreRoundedUp() {
        cooldown.tryUse(ALEX);
        now += 9_700;
        assertEquals(1, cooldown.secondsLeft(ALEX));
    }

    @Test
    void useAfterPeriodIsAllowed() {
        cooldown.tryUse(ALEX);
        now += 10_000;
        assertTrue(cooldown.tryUse(ALEX));
    }

    @Test
    void playersAreIndependent() {
        cooldown.tryUse(ALEX);
        assertTrue(cooldown.tryUse(STEVE));
    }

    @Test
    void zeroPeriodNeverBlocks() {
        Cooldown none = new Cooldown(Duration.ZERO, () -> now);
        assertTrue(none.tryUse(ALEX));
        assertTrue(none.tryUse(ALEX));
    }

    @Test
    void negativePeriodIsRejected() {
        assertThrows(IllegalArgumentException.class,
            () -> new Cooldown(Duration.ofSeconds(-1), () -> now));
    }
}
