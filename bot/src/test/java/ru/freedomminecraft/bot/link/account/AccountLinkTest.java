package ru.freedomminecraft.bot.link.account;

import java.time.Instant;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertThrows;

class AccountLinkTest {
    private static final UUID STEVE = UUID.fromString("8667ba71-b85a-4004-af54-457a9734eed7");
    private static final Instant NOW = Instant.parse("2026-12-05T18:00:00Z");

    @Test
    void blankNickIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> new AccountLink(1L, STEVE, " ", NOW));
    }

    @Test
    void missingPlayerIsRejected() {
        assertThrows(NullPointerException.class, () -> new AccountLink(1L, null, "Steve", NOW));
    }

    @Test
    void missingTimeIsRejected() {
        assertThrows(NullPointerException.class, () -> new AccountLink(1L, STEVE, "Steve", null));
    }
}
