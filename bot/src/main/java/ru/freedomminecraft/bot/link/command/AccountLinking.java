package ru.freedomminecraft.bot.link.command;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import ru.freedomminecraft.bot.ui.callback.CallbackContext;
import ru.freedomminecraft.bot.ui.callback.CallbackHandler;
import ru.freedomminecraft.bot.ui.callback.CallbackResult;
import ru.freedomminecraft.bot.ui.dialog.Dialog;
import ru.freedomminecraft.bot.ui.dialog.DialogSessions;
import ru.freedomminecraft.bot.ui.format.Html;
import ru.freedomminecraft.bot.link.AttemptLimiter;
import ru.freedomminecraft.bot.link.LinkRequestHandler;
import ru.freedomminecraft.bot.link.account.AccountLink;
import ru.freedomminecraft.bot.link.account.LinkRepository;
import ru.freedomminecraft.bot.link.code.LinkCode;
import ru.freedomminecraft.bot.link.code.LinkCodes;
import ru.freedomminecraft.bot.link.code.PendingCode;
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

    static final String OUTDATED = "Кнопка устарела.";
    static final String DECLINED = "Привязка отменена.";
    static final String TIME_IS_OUT = "Время на подтверждение вышло. Начните заново: /link";
    static final String TAKEN = "Этот игровой аккаунт уже привязан к другому Telegram.";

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

    /** Нажата «Да, это я» или «Нет». Данные кнопки: {@code yes:<uuid>} или {@code no:<uuid>}. */
    @Override
    public synchronized CallbackResult handle(CallbackContext context) {
        long userId = context.userId();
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
            return CallbackResult.update(Reply.of(DECLINED));
        }
        if (!answer.equals(YES)) {
            return CallbackResult.notice(OUTDATED);
        }

        dialogs.finish(userId);
        Instant now = clock.instant();
        if (!now.isBefore(waiting.deadline())) {
            return CallbackResult.update(Reply.of(TIME_IS_OUT));
        }
        try {
            links.save(new AccountLink(userId, waiting.playerId(), waiting.nick(), now));
        } catch (IllegalStateException e) {
            return CallbackResult.update(Reply.of(TAKEN));
        }
        return CallbackResult.update(Reply.of(linked(waiting.nick())));
    }

    static Reply question(UUID playerId, String nick) {
        InlineButton yes = new InlineButton("Да, это я", PREFIX + SEPARATOR + YES + SEPARATOR + playerId);
        InlineButton no = new InlineButton("Нет", PREFIX + SEPARATOR + NO + SEPARATOR + playerId);
        String text = "Привязать Telegram к игровому аккаунту " + Html.bold(nick) + "?\n\n"
            + "Если код вводили не вы — нажмите «Нет».";
        return Reply.withKeyboard(text, new InlineKeyboard(List.of(List.of(yes, no))));
    }

    static String linked(String nick) {
        return "Аккаунт " + Html.bold(nick) + " привязан.";
    }
}
