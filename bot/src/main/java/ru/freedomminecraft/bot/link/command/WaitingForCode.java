package ru.freedomminecraft.bot.link.command;

import ru.freedomminecraft.bot.ui.command.CommandContext;
import ru.freedomminecraft.bot.ui.dialog.Dialog;
import ru.freedomminecraft.bot.ui.format.Html;
import ru.freedomminecraft.bot.link.code.LinkCode;
import ru.freedomminecraft.bot.link.code.LinkCodes;
import ru.freedomminecraft.bot.ui.reply.Reply;
import ru.freedomminecraft.bot.ui.format.Emoji;

class WaitingForCode implements Dialog {
    static final String EXPIRED =
        Html.title(Emoji.TIMER, "СРОК ДЕЙСТВИЯ КОДА ИСТЁК") + "\n\n"
            + Html.line(Emoji.WARNING, "Этот код больше недействителен.") + "\n\n"
            + Html.line(Emoji.LINK, "Получить новый код — /link");

    private final LinkCode code;
    private final LinkCodes codes;

    WaitingForCode(LinkCode code, LinkCodes codes) {
        this.code = code;
        this.codes = codes;
    }

    LinkCode code() {
        return code;
    }

    @Override
    public Reply onText(CommandContext context) {
        if (codes.findActive(code).isEmpty()) {
            return Reply.of(EXPIRED);
        }
        return Reply.of(reminder(code));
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
