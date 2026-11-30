package ru.freedomminecraft.bot.api;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class ApiKeyCheckTest {

    private final ApiKeyCheck check = new ApiKeyCheck("secret");

    @Test
    void acceptsCorrectKey() {
        assertTrue(check.matches("secret"));
    }

    @Test
    void rejectsWrongKey() {
        assertFalse(check.matches("wrong"));
    }

    @Test
    void rejectsKeyWithDifferentCase() {
        assertFalse(check.matches("SECRET"));
    }

    @Test
    void rejectsMissingKey() {
        assertFalse(check.matches(null));
    }

    @Test
    void rejectsEmptyKey() {
        assertFalse(check.matches(""));
    }
}
