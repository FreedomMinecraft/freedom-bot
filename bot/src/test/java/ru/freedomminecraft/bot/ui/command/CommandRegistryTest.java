package ru.freedomminecraft.bot.ui.command;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import ru.freedomminecraft.bot.ui.command.Command;
import ru.freedomminecraft.bot.ui.command.CommandRegistry;
import ru.freedomminecraft.bot.ui.command.basic.AuthorCommand;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class CommandRegistryTest {

    private final CommandRegistry registry = new CommandRegistry();

    @Test
    void findsRegisteredCommandByName() {
        AuthorCommand author = new AuthorCommand();
        registry.register(author);

        Optional<Command> found = registry.find("author");

        assertTrue(found.isPresent());
        assertSame(author, found.get());
    }

    @Test
    void returnsEmptyForUnknownCommand() {
        assertTrue(registry.find("asdfsdfg").isEmpty());
    }

    @Test
    void rejectDuplicateName() {
        registry.register(new AuthorCommand());

        assertThrows(IllegalArgumentException.class, () -> registry.register(new AuthorCommand()));
    }

    @Test
    void allReturnsRegisterCommands() {
        registry.register(new AuthorCommand());

        List<Command> all = registry.all();

        assertEquals(1, all.size());
        assertEquals("author", all.get(0).name());
    }
}
