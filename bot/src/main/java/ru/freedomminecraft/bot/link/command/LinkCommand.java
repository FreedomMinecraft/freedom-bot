package ru.freedomminecraft.bot.link.command;

import java.util.List;
import java.util.Optional;

import ru.freedomminecraft.bot.ui.command.Command;
import ru.freedomminecraft.bot.ui.command.CommandContext;
import ru.freedomminecraft.bot.ui.command.CommandGroup;
import ru.freedomminecraft.bot.privacy.command.ConsentCommand;
import ru.freedomminecraft.bot.privacy.ConsentRepository;
import ru.freedomminecraft.bot.ui.command.basic.CancelCommand;
import ru.freedomminecraft.bot.ui.dialog.DialogSessions;
import ru.freedomminecraft.bot.ui.format.Html;
import ru.freedomminecraft.bot.link.account.AccountLink;
import ru.freedomminecraft.bot.link.account.LinkRepository;
import ru.freedomminecraft.bot.link.code.LinkCode;
import ru.freedomminecraft.bot.link.code.LinkCodes;
import ru.freedomminecraft.bot.link.code.PendingCode;
import ru.freedomminecraft.bot.ui.reply.InlineKeyboard;
import ru.freedomminecraft.bot.ui.reply.Reply;

public class LinkCommand implements Command{
    private final LinkRepository links;
    private final LinkCodes codes;
    private final DialogSessions dialogs;
    private final ConsentRepository consents;

    public LinkCommand(LinkRepository links, LinkCodes codes, DialogSessions dialogs, ConsentRepository consents) {
        this.links = links;
        this.codes = codes;
        this.dialogs = dialogs;
        this.consents = consents;
    }

    @Override
    public String name() {
        return "link";
    }

    @Override
    public String description() {
        return "Привязать игровой аккаунт";
    }

    @Override
    public CommandGroup group() {
        return CommandGroup.BASIC;
    }

    @Override
    public Reply execute(CommandContext context) {
        if (!consents.hasConsent(context.userId())) {
            return ConsentCommand.offer();
        }
        Optional<AccountLink> existing = links.findByUser(context.userId());
        if (existing.isPresent()) {
            return Reply.of(alreadyLinked(existing.get().nick()));
        }

        PendingCode pending = codes.issue(context.userId());
        dialogs.moveTo(context.userId(), new WaitingForCode(pending.code(), codes));

        InlineKeyboard keyboard = new InlineKeyboard(List.of(List.of(CancelCommand.cancelButton())));
        return Reply.withKeyboard(instruction(pending.code()), keyboard);
    }

    static String alreadyLinked(String nick) {
        return "Аккаунт уже привязан к нику " + Html.bold(nick) + ".\n"
            + "Отвязать - в /me.";
    }

    static String instruction(LinkCode code) {
        return "Зайдите на сервер и введите:\n"
            + Html.code("/tglink " + code.value()) + "\n\n"
            + "Код действует " + LinkCodes.LIFETIME.toMinutes() + " минут.";
    }
}
