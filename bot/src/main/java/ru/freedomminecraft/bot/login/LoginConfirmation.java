package ru.freedomminecraft.bot.login;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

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
        InlineButton yes = new InlineButton("Это я", callbackData("yes:" + a.requestId()));
        InlineButton no = new InlineButton("Не я", callbackData("no:" + a.requestId()));
        return Reply.withKeyboard(
            "Вход на сервер в аккаунт " + Html.bold(nick) + " с нового IP "
                + Html.code(a.ip()) + ". Это вы? У вас 2 минуты.",
            new InlineKeyboard(List.of(List.of(yes, no))));
    }

    @Override
    public synchronized CallbackResult handle(CallbackContext context) {
        if (context.chatId() != context.userId()) {
            return CallbackResult.notice("Запрос устарел.");
        }
        String[] parts = context.payload().split(":", 2);
        if (parts.length != 2 || !(parts[0].equals("yes") || parts[0].equals("no"))) {
            return CallbackResult.notice("Запрос устарел.");
        }
        UUID requestId;
        try {
            requestId = UUID.fromString(parts[1]);
        } catch (IllegalArgumentException e) {
            return CallbackResult.notice("Запрос устарел.");
        }
        LoginAttempt a = attempts.findByRequest(requestId).orElse(null);
        if (a == null || a.userId() != context.userId() || !stillLinked(a)) {
            return CallbackResult.notice("Запрос устарел.");
        }
        if (status(a.playerId()) != LoginStatus.PENDING) {
            return CallbackResult.notice("Запрос устарел.");
        }
        if (parts[0].equals("no")) {
            attempts.save(a.withStatus(LoginStatus.DENIED));
            return CallbackResult.update(Reply.of(
                "Вход отклонён. Если это были не вы, смените пароль на сервере."));
        }
        trustedIps.remember(a.userId(), a.playerId(), a.ip());
        attempts.save(a.withStatus(LoginStatus.CONFIRMED));
        return CallbackResult.update(Reply.of("Вход подтверждён, IP запомнен."));
    }

    public synchronized String describeAttempt(long userId) {
        return links.findByUser(userId)
            .flatMap(link -> attempts.findByPlayer(link.playerId()))
            .filter(a -> a.userId() == userId)
            .map(a -> Html.code(a.ip()) + " — " + a.statusAt(clock.instant())
                + ", " + a.createdAt() + ", ID " + Html.code(a.requestId().toString()))
            .orElse("нет");
    }

    public synchronized boolean unlink(long userId) {
        attempts.deleteByUser(userId);
        trustedIps.deleteByUser(userId);
        return links.unlink(userId);
    }
}
