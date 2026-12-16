package ru.freedomminecraft.bot.link.command;

import ru.freedomminecraft.bot.ui.command.CommandContext;
import ru.freedomminecraft.bot.ui.dialog.Dialog;
import ru.freedomminecraft.bot.ui.format.Html;
import ru.freedomminecraft.bot.link.code.LinkCode;
import ru.freedomminecraft.bot.link.code.LinkCodes;
import ru.freedomminecraft.bot.ui.reply.Reply;

class WaitingForCode implements Dialog {
    static final String EXPIRED = "Код истек. Получите новый: /link";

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
        return "Код вводится не здесь, а в игре:\n"
            + Html.code("/tglink " + code.value()) + "\n\n"
            + "Передумали - /cancel";
    }
}
