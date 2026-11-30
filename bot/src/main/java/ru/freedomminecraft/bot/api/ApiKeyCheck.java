package ru.freedomminecraft.bot.api;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

public final class ApiKeyCheck {

    private final byte[] expected;

    public ApiKeyCheck(String expectedKey) {
        this.expected = expectedKey.getBytes(StandardCharsets.UTF_8);
    }

    public boolean matches(String providedKey) {
        if (providedKey == null) {
            return false;
        }
        byte[] provided = providedKey.getBytes(StandardCharsets.UTF_8);
        return MessageDigest.isEqual(expected, provided);
    }
}
