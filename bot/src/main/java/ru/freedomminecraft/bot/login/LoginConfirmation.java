package ru.freedomminecraft.bot.login;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.UUID;

import ru.freedomminecraft.bot.ui.format.Emoji;
import ru.freedomminecraft.bot.ui.format.Html;
import ru.freedomminecraft.bot.link.account.*;
import ru.freedomminecraft.bot.privacy.ConsentRepository;
import ru.freedomminecraft.bot.ui.callback.CallbackContext;
import ru.freedomminecraft.bot.ui.callback.CallbackHandler;
import ru.freedomminecraft.bot.ui.callback.CallbackResult;
import ru.freedomminecraft.bot.ui.reply.InlineButton;
import ru.freedomminecraft.bot.ui.reply.InlineKeyboard;
import ru.freedomminecraft.bot.ui.reply.MessageSender;
import ru.freedomminecraft.bot.ui.reply.Reply;
import ru.freedomminecraft.common.api.login.LoginResult;
import ru.freedomminecraft.common.api.login.status.LoginStatus;
import ru.freedomminecraft.common.api.login.LoginResponse;

public class LoginConfirmation implements CallbackHandler {
    private static final String OUTDATED = "Запрос входа больше не действует.";
    private static final DateTimeFormatter DATE_TIME =
        DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm:ss").withZone(ZoneId.of("Europe/Moscow"));

    private final LinkRepository links;
    private final ConsentRepository consents;
    private final TrustedIpRepository trustedIps;
    private final LoginAttemptRepository attempts;
    private final MessageSender sender;
    private final Clock clock;

    public LoginConfirmation(LinkRepository links, ConsentRepository consents,
                             TrustedIpRepository trustedIps, LoginAttemptRepository attempts,
                             MessageSender sender, Clock clock) {
        this.links = links;
        this.consents = consents;
        this.trustedIps = trustedIps;
        this.attempts = attempts;
        this.sender = sender;
        this.clock = clock;
    }

    public LoginResult request(UUID playerId, String ip) {
        return requestWithId(playerId, ip).result();
    }

    public synchronized LoginResponse requestWithId(UUID playerId, String ip) {
        return requestWithId(playerId, ip, 0).orElseThrow();
    }

    public synchronized java.util.Optional<LoginResponse> requestWithId(UUID playerId, String ip, long order) {
        AccountLink link = links.findByPlayer(playerId).orElse(null);
        if (link == null) {
            return java.util.Optional.of(new LoginResponse(LoginResult.NOT_LINKED, null));
        }
        if (!consents.hasConsent(link.userId())) {
            throw new IllegalStateException("Нет действующего согласия");
        }
        if (order != 0 && !attempts.acceptOrder(playerId, link.userId(), order)) {
            return java.util.Optional.empty();
        }
        Instant now = clock.instant();
        LoginAttempt previous = attempts.findByPlayer(playerId).orElse(null);
        if (trustedIps.isTrusted(link.userId(), playerId, ip)) {
            if (previous != null && previous.statusAt(now) == LoginStatus.PENDING) {
                attempts.save(previous.withStatus(LoginStatus.EXPIRED));
            }
            return java.util.Optional.of(new LoginResponse(LoginResult.KNOWN_IP, null));
        }
        if (previous != null && previous.userId() == link.userId()
            && previous.ip().equals(ip) && previous.statusAt(now) == LoginStatus.PENDING) {
            return java.util.Optional.of(new LoginResponse(LoginResult.CONFIRM_SENT, previous.requestId().toString()));
        }
        LoginAttempt attempt = new LoginAttempt(UUID.randomUUID(), playerId, link.userId(),
            ip, now, LoginStatus.PENDING);
        attempts.save(attempt);
        try {
            sender.send(link.userId(), question(attempt, link.nick()));
        } catch (RuntimeException e) {
            attempts.save(attempt.withStatus(LoginStatus.EXPIRED));
            throw e;
        }
        return java.util.Optional.of(new LoginResponse(LoginResult.CONFIRM_SENT, attempt.requestId().toString()));
    }

    public synchronized LoginStatus status(UUID playerId) {
        LoginAttempt attempt = attempts.findByPlayer(playerId).orElse(null);
        if (attempt == null || !stillLinked(attempt)) {
            return LoginStatus.EXPIRED;
        }
        LoginStatus status = attempt.statusAt(clock.instant());
        if (status != attempt.status()) {
            attempts.save(attempt.withStatus(status));
        }
        return status;
    }

    public synchronized LoginStatus status(UUID playerId, UUID requestId) {
        LoginAttempt attempt = attempts.findByPlayer(playerId).orElse(null);
        if (attempt == null || !attempt.requestId().equals(requestId)) {
            return LoginStatus.EXPIRED;
        }
        return status(playerId);
    }

    private boolean stillLinked(LoginAttempt a) {
        return consents.hasConsent(a.userId())
            && links.findByUser(a.userId())
            .map(link -> link.playerId().equals(a.playerId())).orElse(false);
    }

    @Override
    public String prefix() {
        return "login";
    }

    private Reply question(LoginAttempt a, String nick) {
        InlineButton yes = new InlineButton(Emoji.CHECK, "Это я", callbackData("yes:" + a.requestId()));
        InlineButton no = new InlineButton(Emoji.CROSS, "Не я", callbackData("no:" + a.requestId()));

        String text = Html.title(Emoji.SHIELD, "ПОДТВЕРЖДЕНИЕ ВХОДА") + "\n\n"
            + Html.line(Emoji.WARNING, "Попытка входа с нового IP-адреса.") + "\n\n"
            + Html.field(Emoji.PLAYER, "Никнейм", nick) + "\n"
            + requestDetails(a) + "\n"
            + Html.field(Emoji.TIMER, "Время на подтверждение", LoginAttempt.LIFETIME.toMinutes() + " мин.")
            + "\n\n" + Html.quote("Если вы сейчас не заходите на сервер, нажмите «Не я» и смените пароль.");

        return Reply.withKeyboard(text, new InlineKeyboard(List.of(List.of(yes, no))));
    }

    private static String requestDetails(LoginAttempt a) {
        return Html.line(Emoji.GLOBE, "IP-адрес: ") + Html.code(a.ip()) + "\n"
            + Html.field(Emoji.CALENDAR, "Время запроса", DATE_TIME.format(a.createdAt()) + " МСК");
    }

    private static String confirmed(LoginAttempt a) {
        return Html.title(Emoji.CHECK, "ВХОД ПОДТВЕРЖДЁН") + "\n\n"
            + requestDetails(a) + "\n\n"
            + Html.line(Emoji.SHIELD, "IP-адрес добавлен в список доверенных.") + "\n\n"
            + Html.italic("При следующем входе с этого IP-адреса подтверждение не потребуется.");
    }

    private static String denied(LoginAttempt a) {
        return Html.title(Emoji.CROSS, "ВХОД ОТКЛОНЁН") + "\n\n"
            + requestDetails(a) + "\n\n"
            + Html.subtitle(Emoji.WARNING, "БЕЗОПАСНОСТЬ АККАУНТА") + "\n\n"
            + Html.quote("Если вы не пытались войти в аккаунт, смените пароль на сервере.") + "\n\n"
            + Html.line(Emoji.SOS, "Обратиться в поддержку — /admins");
    }

    @Override
    public synchronized CallbackResult handle(CallbackContext context) {
        if (context.chatId() != context.userId()) {
            return CallbackResult.notice(OUTDATED);
        }
        String[] parts = context.payload().split(":", 2);
        if (parts.length != 2 || !(parts[0].equals("yes") || parts[0].equals("no"))) {
            return CallbackResult.notice(OUTDATED);
        }
        UUID requestId;
        try {
            requestId = UUID.fromString(parts[1]);
        } catch (IllegalArgumentException e) {
            return CallbackResult.notice(OUTDATED);
        }
        LoginAttempt a = attempts.findByRequest(requestId).orElse(null);
        if (a == null || a.userId() != context.userId() || !stillLinked(a)) {
            return CallbackResult.notice(OUTDATED);
        }
        if (status(a.playerId()) != LoginStatus.PENDING) {
            return CallbackResult.notice(OUTDATED);
        }
        if (parts[0].equals("no")) {
            attempts.save(a.withStatus(LoginStatus.DENIED));
            return CallbackResult.update(Reply.of(denied(a)));
        }
        trustedIps.remember(a.userId(), a.playerId(), a.ip());
        attempts.save(a.withStatus(LoginStatus.CONFIRMED));
        return CallbackResult.update(Reply.of(confirmed(a)));
    }

    public synchronized String describeAttempt(long userId) {
        return links.findByUser(userId)
            .flatMap(link -> attempts.findByPlayer(link.playerId()))
            .filter(a -> a.userId() == userId)
            .map(this::attemptInfo)
            .orElseGet(() -> Html.italic("Запросов на вход пока нет."));
    }

    private String attemptInfo(LoginAttempt a) {
        String status = switch (a.statusAt(clock.instant())) {
            case PENDING -> Html.field(Emoji.TIMER, "Статус", "Ожидает подтверждения");
            case CONFIRMED -> Html.field(Emoji.CHECK, "Статус", "Подтверждён");
            case DENIED -> Html.field(Emoji.CROSS, "Статус", "Отклонён");
            case EXPIRED -> Html.field(Emoji.WARNING, "Статус", "Запрос недействителен");
        };
        return status + "\n" + requestDetails(a) + "\n"
            + Html.line(Emoji.KEY, "ID запроса: ") + Html.code(a.requestId().toString());
    }

    public synchronized boolean unlink(long userId) {
        attempts.deleteByUser(userId);
        trustedIps.deleteByUser(userId);
        return links.unlink(userId);
    }
}
