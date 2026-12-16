package ru.freedomminecraft.bot.ui.command.basic;

import ru.freedomminecraft.bot.ui.callback.CallbackContext;
import ru.freedomminecraft.bot.ui.callback.CallbackHandler;
import ru.freedomminecraft.bot.ui.callback.CallbackResult;
import ru.freedomminecraft.bot.ui.command.Command;
import ru.freedomminecraft.bot.ui.command.CommandContext;
import ru.freedomminecraft.bot.ui.command.CommandGroup;
import ru.freedomminecraft.bot.ui.dialog.DialogSessions;
import ru.freedomminecraft.bot.ui.reply.InlineButton;
import ru.freedomminecraft.bot.ui.reply.Reply;
import ru.freedomminecraft.bot.ui.format.Emoji;
import ru.freedomminecraft.bot.ui.format.Html;

public class CancelCommand implements Command, CallbackHandler{
    static final String PREFIX = "cancel";
    static final String CANCELLED =
        Html.line(Emoji.CROSS, "Действие отменено.") + "\n\n"
            + Html.line(Emoji.COMPASS, "Главное меню — /menu");
    static final String NOTHING_TO_CANCEL =
        Html.line(Emoji.THINKING, "Сейчас нет активных действий.") + "\n\n"
            + Html.line(Emoji.COMPASS, "Главное меню — /menu");

    private final DialogSessions dialogs;

    public CancelCommand(DialogSessions dialogs) {
        this.dialogs = dialogs;
    }

    public static InlineButton cancelButton() {
        return new InlineButton(Emoji.CROSS, "Отмена", PREFIX + SEPARATOR + "dialog");
    }

    @Override
    public String name() {
        return "cancel";
    }

    @Override
    public String description() {
        return "Отменить текущее действие";
    }

    @Override
    public CommandGroup group() {
        return CommandGroup.BASIC;
    }

    @Override
    public Reply execute(CommandContext context) {
        return Reply.of(cancel(context.userId()));
    }

    @Override
    public String prefix() {
        return PREFIX;
    }

    @Override
    public CallbackResult handle(CallbackContext context) {
        return CallbackResult.update(Reply.of(cancel(context.userId())));
    }

    private String cancel(long userId) {
        return dialogs.cancel(userId) ? CANCELLED : NOTHING_TO_CANCEL;
    }
}
