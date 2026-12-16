package ru.freedomminecraft.bot.link.command;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import ru.freedomminecraft.bot.link.AttemptLimiter;
import ru.freedomminecraft.bot.link.LinkRequestHandler;
import ru.freedomminecraft.bot.link.account.AccountLink;
import ru.freedomminecraft.bot.link.account.LinkRepository;
import ru.freedomminecraft.bot.link.code.LinkCode;
import ru.freedomminecraft.bot.link.code.LinkCodes;
import ru.freedomminecraft.bot.link.code.PendingCode;
import ru.freedomminecraft.bot.ui.callback.CallbackContext;
import ru.freedomminecraft.bot.ui.callback.CallbackHandler;
import ru.freedomminecraft.bot.ui.callback.CallbackResult;
import ru.freedomminecraft.bot.ui.dialog.Dialog;
import ru.freedomminecraft.bot.ui.dialog.DialogSessions;
import ru.freedomminecraft.bot.ui.format.Emoji;
import ru.freedomminecraft.bot.ui.format.Html;
import ru.freedomminecraft.bot.ui.menu.MainMenu;
import ru.freedomminecraft.bot.ui.reply.InlineButton;
import ru.freedomminecraft.bot.ui.reply.InlineKeyboard;
import ru.freedomminecraft.bot.ui.reply.MessageSender;
import ru.freedomminecraft.bot.ui.reply.Reply;
import ru.freedomminecraft.common.api.link.LinkResult;

/**
 * Вторая половина привязки: плагин прислал код, бот спрашивает владельца Telegram
 * «Привязать к нику X?» и по кнопке сохраняет привязку.
 */
public class AccountLinking implements CallbackHandler, LinkRequestHandler {
    static final String PREFIX = "link";
    static final String YES = "yes";
    static final String NO = "no";

    static final String OUTDATED = "Запрос привязки устарел. Используйте /link.";
    static final String DECLINED =
        Html.title(Emoji.LINK, "ПРИВЯЗКА АККАУНТА") + "\n\n"
            + Html.line(Emoji.CROSS, "Привязка аккаунта отменена.") + "\n\n"
            + Html.line(Emoji.GAMEPAD, "Начать заново — /link");
    static final String TIME_IS_OUT =
        Html.title(Emoji.TIMER, "ВРЕМЯ ВЫШЛО") + "\n\n"
            + Html.line(Emoji.WARNING, "Время на подтверждение привязки истекло.") + "\n\n"
            + Html.line(Emoji.LINK, "Получить новый код — /link");
    static final String TAKEN =
        Html.title(Emoji.WARNING, "ОШИБКА ПРИВЯЗКИ") + "\n\n"
            + Html.line(Emoji.LOCK,
            "Игровой аккаунт уже привязан к другому Telegram.") + "\n\n"
            + Html.line(Emoji.SOS, "Обратиться в поддержку — /admins");

    private final LinkRepository links;
    private final LinkCodes codes;
    private final DialogSessions dialogs;
    private final MessageSender sender;
    private final Clock clock;
    private final AttemptLimiter attempts;

    public AccountLinking(LinkRepository links, LinkCodes codes, DialogSessions dialogs,
                          MessageSender sender, Clock clock, AttemptLimiter attempts) {
        this.links = links;
        this.codes = codes;
        this.dialogs = dialogs;
        this.sender = sender;
        this.clock = clock;
        this.attempts = attempts;
    }

    /** Игрок ввёл код в игре — вызывает HTTP API по запросу плагина. Код как ввёл игрок, любой регистр. */
    @Override
    public synchronized LinkResult request(String rawCode, UUID playerId, String nick) {
        if (attempts.isBlocked(playerId)) {
            return LinkResult.TOO_MANY_ATTEMPTS;
        }
        Optional<PendingCode> pending = parse(rawCode).flatMap(codes::findActive);
        if (pending.isEmpty()) {
            attempts.recordFailure(playerId);
            return LinkResult.INVALID_CODE;
        }
        if (links.findByPlayer(playerId).isPresent()) {
            return LinkResult.ALREADY_LINKED;
        }

        long userId = pending.get().userId();
        codes.discard(userId); // код одноразовый
        Instant deadline = clock.instant().plus(LinkCodes.LIFETIME);
        dialogs.moveTo(userId, new WaitingForConfirmation(playerId, nick, deadline));
        sender.send(userId, question(playerId, nick));
        return LinkResult.CONFIRM_SENT;
    }

    /** То же для уже разобранного кода */
    public LinkResult request(LinkCode code, UUID playerId, String nick) {
        return request(code.value(), playerId, nick);
    }

    /** Код неправильного вида */
    private static Optional<LinkCode> parse(String rawCode) {
        try {
            return Optional.of(LinkCode.parse(rawCode));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }

    @Override
    public String prefix() {
        return PREFIX;
    }

    /**
     * Обрабатывает нажатие «Привязать» или «Отклонить».
     * Данные кнопки: {@code yes:<uuid>} или {@code no:<uuid>}.
     */
    @Override
    public synchronized CallbackResult handle(CallbackContext context) {
        long userId = context.userId();
        if (context.chatId() != userId) {
            return CallbackResult.notice(LinkCommand.PRIVATE_ONLY);
        }
        String[] parts = context.payload().split(SEPARATOR, 2);
        Optional<Dialog> step = dialogs.current(userId);

        if (parts.length != 2
            || !(step.orElse(null) instanceof WaitingForConfirmation waiting)
            || !waiting.playerId().toString().equals(parts[1])) {
            return CallbackResult.notice(OUTDATED);
        }

        String answer = parts[0];
        if (answer.equals(NO)) {
            dialogs.finish(userId);
            return CallbackResult.update(MainMenu.withBackToCommand(Reply.of(DECLINED), "me"));
        }
        if (!answer.equals(YES)) {
            return CallbackResult.notice(OUTDATED);
        }

        dialogs.finish(userId);
        Instant now = clock.instant();
        if (!now.isBefore(waiting.deadline())) {
            return CallbackResult.update(MainMenu.withBackToCommand(Reply.of(TIME_IS_OUT), "me"));
        }
        try {
            links.save(new AccountLink(userId, waiting.playerId(), waiting.nick(), now));
        } catch (IllegalStateException e) {
            return CallbackResult.update(MainMenu.withBackToCommand(Reply.of(TAKEN), "me"));
        }
        return CallbackResult.update(MainMenu.withBackToCommand(Reply.of(linked(waiting.nick())), "me"));
    }

    static Reply question(UUID playerId, String nick) {
        InlineButton yes = new InlineButton(
            Emoji.CHECK,
            "Привязать",
            PREFIX + SEPARATOR + YES + SEPARATOR + playerId
        );
        InlineButton no = new InlineButton(
            Emoji.CROSS,
            "Отклонить",
            PREFIX + SEPARATOR + NO + SEPARATOR + playerId
        );
        String text = Html.title(Emoji.LINK, "ПОДТВЕРЖДЕНИЕ ПРИВЯЗКИ") + "\n\n"
            + Html.field(Emoji.PLAYER, "Никнейм", nick) + "\n\n"
            + "Привязать этот игровой аккаунт к вашему Telegram?\n\n"
            + Html.quote("Если вы не вводили код в Minecraft, отклоните запрос.");
        return Reply.withKeyboard(text, new InlineKeyboard(List.of(List.of(yes, no))));
    }

    static String linked(String nick) {
        return Html.title(Emoji.CHECK, "АККАУНТ ПРИВЯЗАН") + "\n\n"
            + Html.field(Emoji.PLAYER, "Никнейм", nick) + "\n\n"
            + Html.line(Emoji.SHIELD,
            "Теперь вход с нового IP-адреса потребует подтверждения через Telegram.") + "\n\n"
            + Html.line(Emoji.GAMEPAD, "Управление аккаунтом — /me");
    }
}
