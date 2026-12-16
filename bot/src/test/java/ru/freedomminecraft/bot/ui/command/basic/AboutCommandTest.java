package ru.freedomminecraft.bot.ui.command.basic;

import org.junit.jupiter.api.Test;
import ru.freedomminecraft.bot.ui.command.TestContext;
import ru.freedomminecraft.bot.ui.command.TestContext;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class AboutCommandTest {
    private final AboutCommand about = new AboutCommand();

    @Test
    void nameIsAbout(){
        assertEquals("about", about.name());
    }

    @Test
    void mentionServerName(){
        String answer = about.execute(TestContext.of("")).text();

        assertTrue(answer.contains("FREEDOM"));
    }

    @Test
    void pointsToHelp(){
        String answer = about.execute(TestContext.of("")).text();

        assertTrue(answer.contains("/help"));
    }

    @Test
    void serverAddressCanBeCopied(){
        String answer = about.execute(TestContext.of("")).text();

        assertTrue(answer.contains("<code>freedom.servop.ru</code>"));
    }

    @Test
    void describesImplementedFeatures() {
        String answer = about.execute(TestContext.of("")).text();

        assertTrue(answer.contains("ВОЗМОЖНОСТИ БОТА"));
        assertTrue(answer.contains("ИНФОРМАЦИЯ О СЕРВЕРЕ"));
        assertTrue(answer.contains("Привязка игрового аккаунта"));
        assertTrue(answer.contains("Подтверждение входа"));
        assertFalse(answer.contains("скоро"));
    }
}
