package ru.freedomminecraft.bot.ui.command;

import ru.freedomminecraft.bot.ui.reply.Reply;
import ru.freedomminecraft.bot.ui.dialog.Dialog;
import ru.freedomminecraft.bot.ui.dialog.DialogSessions;

import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class CommandDispatcher {
    private static final Logger log = LoggerFactory.getLogger(CommandDispatcher.class);

    private final CommandParser parser;
    private final CommandRegistry registry;
    private final DialogSessions dialogs;

    public CommandDispatcher (CommandParser parser, CommandRegistry registry, DialogSessions dialogs) {
        this.parser = parser;
        this.registry = registry;
        this.dialogs = dialogs;
    }

    public Optional<Reply> dispatch(long chatId, long userId, String text) {
        Optional<ParsedCommand> parsed = parser.parse(text);
        if (parsed.isEmpty()) {
            return answerDialog(chatId, userId, text);
        }

        ParsedCommand parsedCommand = parsed.get();
        Optional<Command> command = registry.find(parsedCommand.name());
        if (command.isEmpty()) {
            log.info("Неизвестная команда: /{}", parsedCommand.name());
            return Optional.of(SystemMessages.unknownCommand(parsedCommand.name()));
        }

        log.info("Команда: /{}", parsedCommand.name());
        try {
            CommandContext context = new CommandContext(chatId, userId, parsedCommand.argument());
            return Optional.of(command.get().execute(context));
        } catch (RuntimeException e){
            log.error("Ошибка при выполнении команды /{}", parsedCommand.name(), e);
            return Optional.of(SystemMessages.commandFailed(parsedCommand.name()));
        }
    }

    private Optional<Reply> answerDialog(long chatId, long userId, String text) {
        Optional<Dialog> step = dialogs.current(userId);
        if (step.isEmpty()) {
            return Optional.empty();
        }
        try {
            return Optional.of(step.get().onText(new CommandContext(chatId, userId, text)));
        } catch (RuntimeException e) {
            log.error("Ошибка в диалоге пользователя {}", userId, e);
            return Optional.of(SystemMessages.dialogFailed());
        }
    }
}
