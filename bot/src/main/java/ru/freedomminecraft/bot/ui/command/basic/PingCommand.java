package ru.freedomminecraft.bot.ui.command.basic;

import ru.freedomminecraft.bot.ui.command.Command;
import ru.freedomminecraft.bot.ui.command.CommandContext;
import ru.freedomminecraft.bot.ui.reply.Reply;
import ru.freedomminecraft.bot.ui.format.Emoji;
import ru.freedomminecraft.bot.ui.format.Html;

public class PingCommand implements Command {
    @Override
    public String name() {
        return "ping";
    }

    @Override
    public String description() {
        return "Проверить, что бот на связи";
    }

    @Override
    public Reply execute(CommandContext context) {
        return Reply.of(
            Emoji.CHECK.html() + " • " + Html.bold("Pong! Бот на связи.")
        );
    }
}
