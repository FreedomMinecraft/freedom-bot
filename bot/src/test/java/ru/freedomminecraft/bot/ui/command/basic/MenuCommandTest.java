package ru.freedomminecraft.bot.ui.command.basic;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import ru.freedomminecraft.bot.ui.command.CommandRegistry;
import ru.freedomminecraft.bot.ui.command.TestContext;
import ru.freedomminecraft.bot.ui.menu.MainMenu;
import ru.freedomminecraft.bot.ui.reply.Reply;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class MenuCommandTest {
    private CommandRegistry registry;
    private MenuCommand menuCommand;

    @BeforeEach
    void setUp() {
        registry = new CommandRegistry();
        menuCommand = new MenuCommand(new MainMenu(registry));
        registry.register(menuCommand);
    }

    @Test
    void nameIsMenu() {
        assertEquals("menu", menuCommand.name());
    }

    @Test
    void showsButtonsOfRegisteredCommands() {
        registry.register(new AboutCommand());

        Reply reply = menuCommand.execute(TestContext.of(""));

        assertEquals("menu:about", reply.keyboard().orElseThrow().rows().get(0).get(0).callbackData());
    }

    @Test
    void hasNoButtonItself() {
        assertTrue(menuCommand.button().isEmpty());
    }

    @Test
    void appearsInHelpAutomatically() {
        registry.register(new HelpCommand(registry));

        String helpAnswer = registry.find("help").get().execute(TestContext.of("")).text();

        assertTrue(helpAnswer.contains("/menu — Главное меню с кнопками"));
    }
}
