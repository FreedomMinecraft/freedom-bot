package ru.freedomminecraft.bot.link;

import java.util.List;
import java.util.Optional;

import ru.freedomminecraft.bot.command.Command;
import ru.freedomminecraft.bot.command.CommandContext;
import ru.freedomminecraft.bot.command.CommandGroup;
import ru.freedomminecraft.bot.dialog.CancelCommand;
import ru.freedomminecraft.bot.dialog.DialogSessions;
import ru.freedomminecraft.bot.format.Html;
import ru.freedomminecraft.bot.reply.InlineKeyboard;
import ru.freedomminecraft.bot.reply.Reply;

public class LinkCommand implements Command{
    private final LinkRepository links;
    private final LinkCodes codes;
    private final DialogSessions dialogs;

    public LinkCommand(LinkRepository links, LinkCodes codes, DialogSessions dialogs) {
        this.links = links;
        this.codes = codes;
        this.dialogs = dialogs;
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
