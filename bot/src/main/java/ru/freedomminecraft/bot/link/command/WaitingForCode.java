package ru.freedomminecraft.bot.link.command;

import java.util.List;
import java.util.UUID;

import ru.freedomminecraft.bot.link.code.LinkCode;
import ru.freedomminecraft.bot.link.code.LinkCodes;
import ru.freedomminecraft.bot.ui.command.CommandContext;
import ru.freedomminecraft.bot.ui.dialog.Dialog;
import ru.freedomminecraft.bot.ui.format.Emoji;
import ru.freedomminecraft.bot.ui.format.Html;
import ru.freedomminecraft.bot.ui.reply.InlineButton;
import ru.freedomminecraft.bot.ui.reply.InlineKeyboard;
import ru.freedomminecraft.bot.ui.reply.Reply;

class WaitingForCode implements Dialog {
    static final String EXPIRED =
        Html.title(Emoji.TIMER, "СРОК ДЕЙСТВИЯ КОДА ИСТЁК") + "\n\n"
            + Html.line(Emoji.WARNING, "Этот код больше недействителен.") + "\n\n"
            + Html.line(Emoji.LINK, "Получить новый код — /link");

    private final String cancelPayload = "cancel." + UUID.randomUUID();
    private final LinkCode code;
    private final LinkCodes codes;

    WaitingForCode(LinkCode code, LinkCodes codes) {
        this.code = code;
        this.codes = codes;
    }

    String cancelPayload() {
        return cancelPayload;
    }

    Reply message(String text) {
        InlineButton cancel = new InlineButton(Emoji.CROSS, "Отмена", LinkCommand.PREFIX + ":" + cancelPayload);
        return Reply.withKeyboard(text, new InlineKeyboard(List.of(List.of(cancel))));
    }

    LinkCode code() {
        return code;
    }

    @Override
    public Reply onText(CommandContext context) {
        if (context.chatId() != context.userId()) {
            return Reply.of(Html.line(Emoji.LOCK, LinkCommand.PRIVATE_ONLY));
        }
        if (codes.findActive(code).isEmpty()) {
            return LinkCommand.prompt(EXPIRED);
        }
        return message(reminder(code));
    }

    @Override
    public void onCancel(long userId) {
        codes.discard(userId);
    }

    static String reminder(LinkCode code) {
        return Html.title(Emoji.LINK, "ПРИВЯЗКА АККАУНТА") + "\n\n"
            + Html.line(Emoji.WARNING, "Команду необходимо ввести в чате Minecraft.") + "\n\n"
            + Html.code("/tglink " + code.value()) + "\n\n"
            + Html.line(Emoji.CROSS, "Отменить привязку — /cancel");
    }
}
