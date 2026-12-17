package ru.freedomminecraft.bot.ui.command.basic;

import org.junit.jupiter.api.Test;
import ru.freedomminecraft.bot.ui.command.TestContext;
import ru.freedomminecraft.bot.ui.format.Emoji;

import static org.junit.jupiter.api.Assertions.assertEquals;

public class PingCommandTest {

    private final PingCommand ping = new PingCommand();

    @Test
    void nameIsPing(){
        assertEquals("ping", ping.name());
    }

    @Test
    void answersPong() {
        String answer = ping.execute(TestContext.of("")).text();

        assertEquals(
            Emoji.CHECK.html() + " • <b>Pong! Бот на связи.</b>",
            answer
        );
    }

    @Test
    void ignoresArgument() {
        assertEquals(
            ping.execute(TestContext.of("")).text(),
            ping.execute(TestContext.of("123")).text()
        );
    }
}
