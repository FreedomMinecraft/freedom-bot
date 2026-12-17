package ru.freedomminecraft.bot.ui.reply;

import java.nio.charset.StandardCharsets;
import java.util.Objects;
import java.util.Optional;

import ru.freedomminecraft.bot.ui.format.Emoji;

/**
 * Inline-кнопка
 *
 * @param text         надпись на кнопке
 * @param callbackData что бот получит при нажатии
 * @param emoji        премиум-эмодзи кнопки, если задан
 * */

public record InlineButton(String text, String callbackData, Optional<Emoji> emoji) {
    public static final int MAX_CALLBACK_BYTES = 64;

    public InlineButton(String text, String callbackData) {
        this(text, callbackData, Optional.empty());
    }

    public InlineButton(Emoji emoji, String text, String callbackData) {
        this(text, callbackData, Optional.of(emoji));
    }

    public InlineButton {
        Objects.requireNonNull(text, "Не задана надпись на кнопке");
        Objects.requireNonNull(callbackData, "Не заданы данные кнопки");
        Objects.requireNonNull(emoji, "Не задан Optional для эмодзи");

        if (text.isBlank()) {
            throw new IllegalArgumentException("Надпись на кнопке пустая");
        }

        int bytes = callbackData.getBytes(StandardCharsets.UTF_8).length;
        if (bytes == 0 || bytes > MAX_CALLBACK_BYTES) {
            throw new IllegalArgumentException("Данные кнопки должны занимать 1–" + MAX_CALLBACK_BYTES
                + " байт, а занимают " + bytes + ": " + callbackData);
        }
    }
}
