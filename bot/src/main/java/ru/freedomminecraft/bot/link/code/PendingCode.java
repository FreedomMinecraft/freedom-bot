package ru.freedomminecraft.bot.link.code;

import java.time.Instant;
import java.util.Objects;

public record PendingCode(LinkCode code, long userId, Instant expiresAt) {
    public PendingCode {
        Objects.requireNonNull(code, "code");
        Objects.requireNonNull(expiresAt, "expiresAt");
    }
    public boolean isExpired(Instant now) {
        return !now.isBefore(expiresAt);
    }
}
