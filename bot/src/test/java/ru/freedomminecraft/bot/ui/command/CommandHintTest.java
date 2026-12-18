package ru.freedomminecraft.bot.ui.command;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import ru.freedomminecraft.bot.ui.command.Command;
import ru.freedomminecraft.bot.ui.command.CommandContext;
import ru.freedomminecraft.bot.ui.command.CommandHint;
import ru.freedomminecraft.bot.ui.command.CommandRegistry;
import ru.freedomminecraft.bot.ui.command.basic.HelpCommand;
import ru.freedomminecraft.bot.ui.command.basic.AuthorCommand;
import ru.freedomminecraft.bot.ui.reply.Reply;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class CommandHintTest {
    private CommandRegistry registry;

    @BeforeEach
    void setUp() {
        registry = new CommandRegistry();
    }

    private static Command command(String name, String description) {
        return new Command() {
            @Override
            public String name() {
                return name;
            }

            @Override
            public String description() {
                return description;
            }

            @Override
            public Reply execute(CommandContext context) {
                return Reply.of("ok");
            }
        };
    }

    @Test
    void hintsComeFromRegistryInOrder() {
        registry.register(new HelpCommand(registry));
        registry.register(new AuthorCommand());

        List<CommandHint> hints = CommandHint.from(registry);

        assertEquals(2, hints.size());
        assertEquals("help", hints.get(0).command());
        assertEquals("author", hints.get(1).command());
        assertEquals(new AuthorCommand().description(), hints.get(1).description());
    }

    @Test
    void newCommandAppearsInHintsAutomatically() {
        registry.register(command("fly", "Полететь"));

        assertEquals(List.of(new CommandHint("fly", "Полететь")), CommandHint.from(registry));
    }

    @Test
    void emptyRegistryGivesNoHints() {
        assertTrue(CommandHint.from(registry).isEmpty());
    }

    @Test
    void invalidNamesAreSkipped() {
        registry.register(command("Fly", "Заглавная буква"));
        registry.register(command("my-data", "Дефис"));
        registry.register(command("a".repeat(33), "Слишком длинное"));
        registry.register(command("ok_2", "Можно"));

        List<CommandHint> hints = CommandHint.from(registry);

        assertEquals(1, hints.size());
        assertEquals("ok_2", hints.get(0).command());
    }

    @Test
    void blankDescriptionIsSkipped() {
        registry.register(command("fly", "   "));

        assertTrue(CommandHint.from(registry).isEmpty());
    }

    @Test
    void descriptionIsStripped() {
        registry.register(command("fly", "  Полететь  "));

        assertEquals("Полететь", CommandHint.from(registry).get(0).description());
    }

    @Test
    void longDescriptionIsCut() {
        registry.register(command("fly", "x".repeat(300)));

        assertEquals(CommandHint.MAX_DESCRIPTION, CommandHint.from(registry).get(0).description().length());
    }

    @Test
    void atMostHundredHints() {
        for (int i = 0; i < 120; i++) {
            registry.register(command("c" + i, "Команда " + i));
        }

        assertEquals(CommandHint.MAX_COMMANDS, CommandHint.from(registry).size());
    }
}
