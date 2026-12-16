package ru.freedomminecraft.bot.telegram;

import java.util.ArrayList;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.telegram.telegrambots.meta.api.methods.commands.SetMyCommands;
import org.telegram.telegrambots.meta.api.objects.commands.BotCommand;
import org.telegram.telegrambots.meta.exceptions.TelegramApiException;
import org.telegram.telegrambots.meta.generics.TelegramClient;

import ru.freedomminecraft.bot.ui.command.CommandHint;

public class TelegramCommandHints {
    private static final Logger log = LoggerFactory.getLogger(TelegramCommandHints.class);

    private final TelegramClient client;

    public TelegramCommandHints(TelegramClient client) {
        this.client = client;
    }

    public void publish(List<CommandHint> hints) {
        try {
            client.execute(toSetMyCommands(hints));
            log.info("Подсказки команд в Telegram обновлены: {}", hints.size());
        } catch (TelegramApiException e) {
            log.warn("Не удалось обновить подсказки команд: {}", e.getMessage());
        }
    }

    static SetMyCommands toSetMyCommands(List<CommandHint> hints) {
        List<BotCommand> commands = new ArrayList<>();
        for (CommandHint hint : hints) {
            commands.add(BotCommand.builder()
                .command(hint.command())
                .description(hint.description())
                .build());
        }
        return SetMyCommands.builder()
            .commands(commands)
            .build();
    }
}
