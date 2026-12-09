package ru.freedomminecraft.bot.testutil;

import ru.freedomminecraft.bot.command.CommandContext;
import ru.freedomminecraft.bot.dialog.Dialog;
import ru.freedomminecraft.bot.reply.Reply;

public class RecordingDialog implements Dialog {
    private boolean cancelled;

    @Override
    public Reply onText(CommandContext context) {
        return Reply.of("шаг: " + context.argument());
    }

    @Override
    public void onCancel(long userId) {
        cancelled = true;
    }

    public boolean isCancelled() {
        return cancelled;
    }
}
