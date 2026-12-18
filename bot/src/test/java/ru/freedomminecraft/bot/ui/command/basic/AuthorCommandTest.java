package ru.freedomminecraft.bot.ui.command.basic;

import org.junit.jupiter.api.Test;
import ru.freedomminecraft.bot.ui.command.TestContext;
import ru.freedomminecraft.bot.ui.format.Emoji;

import static org.junit.jupiter.api.Assertions.assertEquals;

public class AuthorCommandTest {
    private final AuthorCommand author = new AuthorCommand();

    @Test
    void nameIsAuthor() {
        assertEquals("author", author.name());
    }

    @Test
    void showsOnlyNicknames() {
        String expected = Emoji.STAR.html() + " <b>АВТОРЫ БОТА</b> " + Emoji.STAR.html() + "\n\n"
            + Emoji.PLAYER.html() + " <b>a_yukio</b>\n"
            + Emoji.PLAYER.html() + " <b>ivyxide</b>";

        assertEquals(expected, author.execute(TestContext.of("")).text());
    }
}
