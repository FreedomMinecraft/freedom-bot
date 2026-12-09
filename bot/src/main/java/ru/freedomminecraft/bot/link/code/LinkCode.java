package ru.freedomminecraft.bot.link.code;

import java.util.Locale;
import java.util.Objects;

public record LinkCode(String value) {
    public static final String ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    public static final int LENGTH = 6;

    public LinkCode {
        Objects.requireNonNull(value, "value");
        if (value.length() != LENGTH) {
            throw new IllegalArgumentException("Код должен быть из " + LENGTH + " символов");
        }
        for (char c : value.toCharArray()) {
            if (ALPHABET.indexOf(c) < 0) {
                throw new IllegalArgumentException("Недопустимый символ в коде: " + c);
            }
        }
    }

    public static LinkCode parse(String input) {
        Objects.requireNonNull(input, "input");
        return new LinkCode(input.strip().toUpperCase(Locale.ROOT));
    }
}
