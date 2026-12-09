package ru.freedomminecraft.bot.link.code;

import org.junit.jupiter.api.Test;

import java.util.Random;
import static org.junit.jupiter.api.Assertions.*;

class LinkCodeTest {
    @Test
    void parseIgnoresCaseAndSpaces() {
        assertEquals(new LinkCode("K7M2QX"), LinkCode.parse("  k7m2qx "));
    }

    @Test
    void rejectsWrongLength() {
        assertThrows(IllegalArgumentException.class, () -> new LinkCode("ABC"));
    }

    @Test
    void rejectsLookAlikeSymbols() {
        assertThrows(IllegalArgumentException.class, () -> new LinkCode("ABCDE0")); // ноль
        assertThrows(IllegalArgumentException.class, () -> LinkCode.parse("abcdei")); // I
    }

    @Test
    void generatorMakesValidCodes() {
        LinkCodeGenerator generator = new LinkCodeGenerator(new Random(42));
        for (int i = 0; i < 1000; i++) {
            assertDoesNotThrow(generator::next); // конструктор LinkCode сам проверит код
        }
    }

    @Test
    void sameSeedGivesSameCode() {
        assertEquals(new LinkCodeGenerator(new Random(1)).next(),
            new LinkCodeGenerator(new Random(1)).next());
    }
}
