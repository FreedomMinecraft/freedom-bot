package ru.freedomminecraft.bot.ui.command.basic;

import org.junit.jupiter.api.Test;
import ru.freedomminecraft.bot.ui.command.CommandRegistry;
import ru.freedomminecraft.bot.ui.command.TestContext;

import ru.freedomminecraft.bot.ui.menu.MainMenu;
import ru.freedomminecraft.bot.ui.reply.Reply;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertFalse;

public class StartCommandTest {
    private final StartCommand start = new StartCommand(new MainMenu(new CommandRegistry()));

    @Test
    void nameIsStart(){
        assertEquals("start", start.name());
    }

    @Test
    void mentionServerName(){
        String answer = start.execute(TestContext.of("")).text();

        assertTrue(answer.contains("FREEDOM"));
    }

    @Test
    void pointsToHelp(){
        String answer = start.execute(TestContext.of("")).text();

        assertTrue(answer.contains("/help"));
    }

    @Test
    void usesPremiumEmoji(){
        String answer = start.execute(TestContext.of("")).text();

        assertTrue(answer.contains("<tg-emoji"));
    }

    @Test
    void appearsInHelpAutomatically(){
        CommandRegistry registry = new CommandRegistry();
        registry.register(new HelpCommand(registry));
        registry.register(start);

        String helpAnswer = registry.find("help").get().execute(TestContext.of("")).text();

        assertTrue(helpAnswer.contains("/start — Начать работу с ботом"));
    }


    @Test
    void showsMainMenuButtons(){
        CommandRegistry registry = new CommandRegistry();
        StartCommand startWithMenu = new StartCommand(new MainMenu(registry));
        registry.register(startWithMenu);
        registry.register(new AboutCommand());

        Reply reply = startWithMenu.execute(TestContext.of(""));

        assertEquals("menu:about", reply.keyboard().orElseThrow().rows().get(0).get(0).callbackData());
    }

    @Test
    void describesAvailableFeatures() {
        String answer = start.execute(TestContext.of("")).text();

        assertTrue(answer.contains("расы"));
        assertTrue(answer.contains("игровой аккаунт"));
        assertTrue(answer.contains("розыгрышей"));
        assertFalse(answer.contains("скоро"));
    }
}
