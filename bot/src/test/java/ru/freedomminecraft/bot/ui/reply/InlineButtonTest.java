package ru.freedomminecraft.bot.ui.reply;

import org.junit.jupiter.api.Test;
import ru.freedomminecraft.bot.ui.reply.InlineButton;
import ru.freedomminecraft.bot.ui.format.Emoji;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

public class InlineButtonTest {

    @Test
    void acceptsNormalButton() {
        assertDoesNotThrow(() -> new InlineButton("Ивенты", "sub:EVENT"));
    }

    @Test
    void rejectsBlankText() {
        assertThrows(IllegalArgumentException.class, () -> new InlineButton("  ", "sub:EVENT"));
    }

    @Test
    void rejectsEmptyCallbackData() {
        assertThrows(IllegalArgumentException.class, () -> new InlineButton("Ивенты", ""));
    }

    @Test
    void acceptsExactly64Bytes() {
        assertDoesNotThrow(() -> new InlineButton("Кнопка", "a".repeat(64)));
    }

    @Test
    void rejectsMoreThan64Bytes() {
        assertThrows(IllegalArgumentException.class, () -> new InlineButton("Кнопка", "a".repeat(65)));
    }

    @Test
    void countsBytesNotCharacters() {
        assertThrows(IllegalArgumentException.class, () -> new InlineButton("Кнопка", "я".repeat(40)));
    }

    @Test
    void buttonWithoutEmojiHasEmptyOptional() {
        InlineButton button = new InlineButton("Назад", "menu:back");

        assertTrue(button.emoji().isEmpty());
    }

    @Test
    void buttonKeepsEmojiTextAndCallbackData() {
        InlineButton button = new InlineButton(Emoji.BACK, "Назад", "menu:back");

        assertEquals(Emoji.BACK, button.emoji().orElseThrow());
        assertEquals("Назад", button.text());
        assertEquals("menu:back", button.callbackData());
    }

    @Test
    void rejectsNullEmoji() {
        assertThrows(NullPointerException.class,
            () -> new InlineButton(null, "Назад", "menu:back"));
    }
}
