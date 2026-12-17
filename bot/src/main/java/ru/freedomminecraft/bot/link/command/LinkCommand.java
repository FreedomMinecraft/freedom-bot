package ru.freedomminecraft.bot.link.command;

import java.util.List;
import java.util.Optional;

import ru.freedomminecraft.bot.link.account.AccountLink;
import ru.freedomminecraft.bot.link.account.LinkRepository;
import ru.freedomminecraft.bot.link.code.LinkCode;
import ru.freedomminecraft.bot.link.code.LinkCodes;
import ru.freedomminecraft.bot.link.code.PendingCode;
import ru.freedomminecraft.bot.privacy.ConsentRepository;
import ru.freedomminecraft.bot.privacy.command.ConsentCommand;
import ru.freedomminecraft.bot.ui.callback.CallbackContext;
import ru.freedomminecraft.bot.ui.callback.CallbackHandler;
import ru.freedomminecraft.bot.ui.callback.CallbackResult;
import ru.freedomminecraft.bot.ui.command.Command;
import ru.freedomminecraft.bot.ui.command.CommandContext;
import ru.freedomminecraft.bot.ui.command.CommandGroup;
import ru.freedomminecraft.bot.ui.command.MenuSection;
import ru.freedomminecraft.bot.ui.dialog.DialogSessions;
import ru.freedomminecraft.bot.ui.format.Emoji;
import ru.freedomminecraft.bot.ui.format.Html;
import ru.freedomminecraft.bot.ui.menu.MainMenu;
import ru.freedomminecraft.bot.ui.reply.InlineButton;
import ru.freedomminecraft.bot.ui.reply.InlineKeyboard;
import ru.freedomminecraft.bot.ui.reply.Reply;

public class LinkCommand implements Command, CallbackHandler {
    static final String PREFIX = "bind";
    static final String START = "start";
    static final String PRIVATE_ONLY = "Откройте /link в личном чате с ботом.";
    private static final String OUTDATED = "Кнопка устарела. Откройте /me ещё раз.";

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

    public static Reply prompt(String text) {
        InlineButton start = new InlineButton(Emoji.LINK, "Привязать аккаунт", PREFIX + SEPARATOR + START);
        return MainMenu.withBack(Reply.withKeyboard(text, new InlineKeyboard(List.of(List.of(start)))),
            MenuSection.ACCOUNT);
    }

    @Override
    public String prefix() {
        return PREFIX;
    }

    @Override
    public CallbackResult handle(CallbackContext context) {
        long userId = context.userId();
        if (context.chatId() != userId) {
            return CallbackResult.notice(PRIVATE_ONLY);
        }
        if (START.equals(context.payload())) {
            return CallbackResult.update(execute(new CommandContext(userId, userId, "")));
        }
        synchronized (dialogs) {
            if (!(dialogs.current(userId).orElse(null) instanceof WaitingForCode waiting)
                || !waiting.cancelPayload().equals(context.payload())) {
                return CallbackResult.notice(OUTDATED);
            }
            dialogs.cancel(userId);
        }
        return CallbackResult.update(MainMenu.withBackToCommand(
            Reply.of(Html.line(Emoji.CROSS, "Привязка аккаунта отменена.")), "me"));
    }

    @Override
    public Reply execute(CommandContext context) {
        if (context.chatId() != context.userId()) {
            return Reply.of(Html.line(Emoji.LOCK, PRIVATE_ONLY));
        }
        if (!consents.hasConsent(context.userId())) {
            return ConsentCommand.offer();
        }
        Optional<AccountLink> existing = links.findByUser(context.userId());
        if (existing.isPresent()) {
            return MainMenu.withBackToCommand(Reply.of(alreadyLinked(existing.get().nick())), "me");
        }

        synchronized (dialogs) {
            var current = dialogs.current(context.userId());
            if (current.isPresent() && !(current.get() instanceof WaitingForCode)) {
                return MainMenu.withBackToCommand(Reply.of(Html.line(Emoji.WARNING,
                    "Сначала завершите текущее действие или отмените его через /cancel.")), "me");
            }
            PendingCode pending = codes.issue(context.userId());
            WaitingForCode waiting = new WaitingForCode(pending.code(), codes);
            dialogs.moveTo(context.userId(), waiting);
            return waiting.message(instruction(pending.code()));
        }
    }

    static String alreadyLinked(String nick) {
        return Html.title(Emoji.LINK, "ПРИВЯЗКА АККАУНТА") + "\n\n"
            + Html.line(Emoji.WARNING, "К вашему Telegram уже привязан игровой аккаунт.") + "\n\n"
            + Html.field(Emoji.PLAYER, "Никнейм", nick) + "\n\n"
            + Html.line(Emoji.GAMEPAD, "Управление аккаунтом — /me");
    }

    static String instruction(LinkCode code) {
        return Html.title(Emoji.LINK, "ПРИВЯЗКА АККАУНТА") + "\n\n"
            + Html.line(Emoji.GAMEPAD, "Зайдите на сервер FREEDOM.") + "\n"
            + Html.line(Emoji.KEY, "Введите следующую команду в игровом чате:") + "\n\n"
            + Html.code("/tglink " + code.value()) + "\n\n"
            + Html.field(Emoji.TIMER, "Срок действия кода",
            LinkCodes.LIFETIME.toMinutes() + " минут") + "\n\n"
            + Html.quote(
            "Никому не передавайте этот код, даже представителям администрации."
        );
    }
}
