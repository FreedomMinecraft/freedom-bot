package ru.freedomminecraft.bot.link.account;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public record AccountLink(long userId, UUID playerId, String nick, Instant linkedAt) {
    public AccountLink {
        Objects.requireNonNull(playerId, "playerId");
        Objects.requireNonNull(nick, "nick");
        Objects.requireNonNull(linkedAt, "linkedAt");
        if (nick.isBlank()) {
            throw new IllegalArgumentException("Ник не может быть пустым");
        }
    }
}
