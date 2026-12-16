package ru.freedomminecraft.bot.testutil;

import ru.freedomminecraft.bot.ui.command.CommandContext;
import ru.freedomminecraft.bot.ui.dialog.Dialog;
import ru.freedomminecraft.bot.ui.reply.Reply;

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
