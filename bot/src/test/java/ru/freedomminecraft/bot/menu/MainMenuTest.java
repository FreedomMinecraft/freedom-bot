package ru.freedomminecraft.bot.menu;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import ru.freedomminecraft.bot.command.Command;
import ru.freedomminecraft.bot.command.CommandContext;
import ru.freedomminecraft.bot.command.CommandRegistry;
import ru.freedomminecraft.bot.command.basic.PingCommand;
import ru.freedomminecraft.bot.reply.InlineButton;
import ru.freedomminecraft.bot.reply.Reply;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class MainMenuTest {
    private CommandRegistry registry;
    private MainMenu menu;

    @BeforeEach
    void setUp() {
        registry = new CommandRegistry();
        menu = new MainMenu(registry);
    }

    private static Command commandWithButton(String name, String label) {
        return new Command() {
            @Override
            public String name() {
                return name;
            }

            @Override
            public String description() {
                return "Тестовая команда";
            }

            @Override
            public Reply execute(CommandContext context) {
                return Reply.of("ok");
            }

            @Override
            public Optional<String> button() {
                return Optional.of(label);
            }
        };
    }

    private List<InlineButton> buttons() {
        List<InlineButton> buttons = new ArrayList<>();
        for (List<InlineButton> row : menu.build().keyboard().orElseThrow().rows()) {
            buttons.addAll(row);
        }
        return buttons;
    }

    @Test
    void newCommandAppearsInMenuAutomatically() {
        registry.register(commandWithButton("fly", "Полететь"));

        List<InlineButton> buttons = buttons();

        assertEquals(1, buttons.size());
        assertEquals("Полететь", buttons.get(0).text());
        assertEquals("menu:fly", buttons.get(0).callbackData());
    }

    @Test
    void commandWithoutButtonIsNotInMenu() {
        registry.register(new PingCommand());
        registry.register(commandWithButton("fly", "Полететь"));

        assertEquals(1, buttons().size());
    }

    @Test
    void buttonsGoInRegistrationOrder() {
        registry.register(commandWithButton("fly", "Полететь"));
        registry.register(commandWithButton("swim", "Поплыть"));

        List<InlineButton> buttons = buttons();

        assertEquals("menu:fly", buttons.get(0).callbackData());
        assertEquals("menu:swim", buttons.get(1).callbackData());
    }

    @Test
    void menuWithoutButtonsPointsToHelp() {
        registry.register(new PingCommand());

        Reply reply = menu.build();

        assertTrue(reply.keyboard().isEmpty());
        assertTrue(reply.text().contains("/help"));
    }
}
