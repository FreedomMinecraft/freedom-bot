package ru.freedomminecraft.bot.ui.command.basic;

import ru.freedomminecraft.bot.ui.command.Command;
import ru.freedomminecraft.bot.ui.command.CommandContext;
import ru.freedomminecraft.bot.ui.reply.Reply;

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
        return Reply.of("pong");
    }
}
