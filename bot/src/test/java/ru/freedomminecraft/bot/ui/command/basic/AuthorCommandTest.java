package ru.freedomminecraft.bot.ui.command.basic;

import org.junit.jupiter.api.Test;
import ru.freedomminecraft.bot.ui.command.TestContext;
import ru.freedomminecraft.bot.ui.format.Emoji;
import ru.freedomminecraft.bot.ui.command.TestContext;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class AuthorCommandTest {
    private final AuthorCommand author = new AuthorCommand();

    @Test
    void nameIsAuthor() {
        assertEquals("author", author.name());
    }

    @Test
    void mentionBothAuthors(){
        String answer = author.execute(TestContext.of("")).text();

        assertTrue(answer.contains("@yuknowni"));
        assertTrue(answer.contains("@ivyxide"));
    }

    @Test
    void usesPremiumEmojiAndBoldNames() {
        String answer = author.execute(TestContext.of("")).text();

        assertTrue(answer.contains(Emoji.TELEGRAM.html()));
        assertTrue(answer.contains("<b>Рещиков Андрей</b>"));
        assertTrue(answer.contains("<b>Потапов Вадим</b>"));
    }
}
