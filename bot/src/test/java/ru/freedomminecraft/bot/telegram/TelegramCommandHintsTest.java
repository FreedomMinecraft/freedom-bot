package ru.freedomminecraft.bot.telegram;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.telegram.telegrambots.meta.api.methods.commands.SetMyCommands;
import org.telegram.telegrambots.meta.api.objects.commands.BotCommand;

import ru.freedomminecraft.bot.ui.command.CommandHint;

import static org.junit.jupiter.api.Assertions.assertEquals;

public class TelegramCommandHintsTest {

    @Test
    void convertsEveryHintInOrder() {
        SetMyCommands method = TelegramCommandHints.toSetMyCommands(List.of(
            new CommandHint("start", "Начать работу с ботом"),
            new CommandHint("help", "Список команд")));

        List<BotCommand> commands = method.getCommands();
        assertEquals(2, commands.size());
        assertEquals("start", commands.get(0).getCommand());
        assertEquals("Начать работу с ботом", commands.get(0).getDescription());
        assertEquals("help", commands.get(1).getCommand());
    }

    @Test
    void noHintsGiveEmptyList() {
        SetMyCommands method = TelegramCommandHints.toSetMyCommands(List.of());

        assertEquals(0, method.getCommands().size());
    }
}
