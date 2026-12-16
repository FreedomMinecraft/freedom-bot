package ru.freedomminecraft.bot.login;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import ru.freedomminecraft.bot.ui.callback.CallbackContext;
import ru.freedomminecraft.bot.link.account.*;
import ru.freedomminecraft.bot.privacy.InMemoryConsentRepository;
import ru.freedomminecraft.bot.ui.format.Emoji;
import ru.freedomminecraft.bot.ui.reply.Reply;
import ru.freedomminecraft.bot.testutil.MutableClock;
import ru.freedomminecraft.common.api.login.LoginResult;
import ru.freedomminecraft.common.api.login.status.LoginStatus;
import static org.junit.jupiter.api.Assertions.*;

class LoginConfirmationTest {
    private static final long USER = 200L;
    private static final UUID PLAYER = UUID.fromString("8667ba71-b85a-4004-af54-457a9734eed7");
    private static final String IP = "203.0.113.7";
    private MutableClock clock;
    private InMemoryLinkRepository links;
    private InMemoryTrustedIpRepository ips;
    private InMemoryLoginAttemptRepository attempts;
    private List<Reply> messages;
    private List<Long> recipients;
    private InMemoryConsentRepository consents;
    private LoginConfirmation login;

    @BeforeEach
    void setUp() {
        Instant now = Instant.parse("2026-12-10T00:00:00Z");
        clock = new MutableClock(now);
        links = new InMemoryLinkRepository();
        links.save(new AccountLink(USER, PLAYER, "Steve", now));
        consents = new InMemoryConsentRepository();
        consents.give(USER, now);
        ips = new InMemoryTrustedIpRepository();
        attempts = new InMemoryLoginAttemptRepository();
        messages = new ArrayList<>();
        recipients = new ArrayList<>();
        login = new LoginConfirmation(links, consents, ips, attempts,
            (chat, reply) -> {
                recipients.add(chat);
                messages.add(reply);
            }, clock);
    }

    private String button(int index) {
        return messages.getLast().keyboard().orElseThrow().rows().getFirst()
            .get(index).callbackData().substring("login:".length());
    }

    private void press(long user, String payload) {
        login.handle(new CallbackContext(user, user, 300, payload));
    }

    @Test
    void yesConfirmsAndRemembersIp() {
        assertEquals(LoginResult.CONFIRM_SENT, login.request(PLAYER, IP));
        assertEquals(LoginStatus.PENDING, login.status(PLAYER));
        press(USER, button(0));
        assertEquals(LoginStatus.CONFIRMED, login.status(PLAYER));
        assertTrue(ips.isTrusted(USER, PLAYER, IP));
        assertEquals(LoginResult.KNOWN_IP, login.request(PLAYER, IP));
    }

    @Test
    void noDeniesWithoutTrust() {
        login.request(PLAYER, IP);
        press(USER, button(1));
        assertEquals(LoginStatus.DENIED, login.status(PLAYER));
        assertFalse(ips.isTrusted(USER, PLAYER, IP));
    }

    @Test
    void expiresExactlyAtTwoMinutes() {
        login.request(PLAYER, IP);
        clock.advance(Duration.ofMinutes(2));
        press(USER, button(0));
        assertEquals(LoginStatus.EXPIRED, login.status(PLAYER));
        assertFalse(ips.isTrusted(USER, PLAYER, IP));
    }

    @Test
    void samePendingIpDoesNotSendTwice() {
        login.request(PLAYER, IP);
        login.request(PLAYER, IP);
        assertEquals(1, messages.size());
    }

    @Test
    void oldButtonCannotConfirmNewIp() {
        login.request(PLAYER, IP);
        String old = button(0);
        login.request(PLAYER, "203.0.113.8");
        press(USER, old);
        assertEquals(LoginStatus.PENDING, login.status(PLAYER));
        assertTrue(ips.findByUser(USER).isEmpty());
    }

    @Test
    void strangerCannotConfirm() {
        login.request(PLAYER, IP);
        press(USER + 1, button(0));
        assertEquals(LoginStatus.PENDING, login.status(PLAYER));
        assertTrue(ips.findByUser(USER).isEmpty());
    }

    @Test
    void unlinkClearsTrustAndAttempt() {
        login.request(PLAYER, IP);
        press(USER, button(0));
        assertTrue(login.unlink(USER));
        assertEquals(LoginStatus.EXPIRED, login.status(PLAYER));
        assertTrue(attempts.findByPlayer(PLAYER).isEmpty());
        assertTrue(ips.findByUser(USER).isEmpty());
    }

    @Test
    void unknownPlayerIsNotLinked() {
        assertEquals(LoginResult.NOT_LINKED, login.request(UUID.randomUUID(), IP));
        assertTrue(messages.isEmpty());
    }

    @Test
    void missingAttemptIsExpired() {
        assertEquals(LoginStatus.EXPIRED, login.status(UUID.randomUUID()));
    }

    @Test
    void deniedAttemptCannotBeConfirmedLater() {
        login.request(PLAYER, IP);
        String yes = button(0);
        press(USER, button(1));
        press(USER, yes);
        assertEquals(LoginStatus.DENIED, login.status(PLAYER));
        assertFalse(ips.isTrusted(USER, PLAYER, IP));
    }

    @Test
    void newLoginAfterDenialSendsNewQuestion() {
        login.request(PLAYER, IP);
        String old = button(0);
        press(USER, button(1));
        assertEquals(LoginResult.CONFIRM_SENT, login.request(PLAYER, IP));
        assertEquals(2, messages.size());
        assertNotEquals(old, button(0));
        assertEquals(LoginStatus.PENDING, login.status(PLAYER));
    }

    @Test
    void yesOneSecondBeforeDeadlineWorks() {
        login.request(PLAYER, IP);
        clock.advance(Duration.ofSeconds(119));
        press(USER, button(0));
        assertEquals(LoginStatus.CONFIRMED, login.status(PLAYER));
        assertTrue(ips.isTrusted(USER, PLAYER, IP));
    }

    @Test
    void messageGoesToAccountOwner() {
        login.request(PLAYER, IP);
        assertEquals(List.of(USER), recipients);
    }

    @Test
    void groupCallbackCannotConfirm() {
        login.request(PLAYER, IP);
        var result = login.handle(new CallbackContext(-100L, USER, 300, button(0)));
        assertTrue(result.notice().isPresent());
        assertEquals(LoginStatus.PENDING, login.status(PLAYER));
        assertFalse(ips.isTrusted(USER, PLAYER, IP));
    }

    @Test
    void failedMessageDoesNotTrustIp() {
        LoginConfirmation failing = new LoginConfirmation(links, consents, ips,
            attempts, (chat, reply) -> {
            throw new IllegalStateException("test failure");
        }, clock);
        assertThrows(IllegalStateException.class, () -> failing.request(PLAYER, IP));
        assertEquals(LoginStatus.EXPIRED, failing.status(PLAYER));
        assertFalse(ips.isTrusted(USER, PLAYER, IP));
    }

    @Test
    void unlinkWhilePendingInvalidatesOldButton() {
        login.request(PLAYER, IP);
        String old = button(0);
        login.unlink(USER);
        press(USER, old);
        assertEquals(LoginStatus.EXPIRED, login.status(PLAYER));
        assertTrue(ips.findByUser(USER).isEmpty());
    }

    @Test
    void loginQuestionHasFormattedDetails() {
        login.request(PLAYER, IP);
        String text = messages.getLast().text();
        assertTrue(text.contains("ПОДТВЕРЖДЕНИЕ ВХОДА"));
        assertTrue(text.contains(Emoji.SHIELD.html()));
        assertTrue(text.contains("<b>Steve</b>"));
        assertTrue(text.contains("<code>" + IP + "</code>"));
        assertTrue(text.contains(LoginAttempt.LIFETIME.toMinutes() + " мин."));
        assertTrue(text.contains("<blockquote>"));
    }

    @Test
    void loginQuestionHasPremiumButtons() {
        login.request(PLAYER, IP);
        var buttons = messages.getLast().keyboard().orElseThrow().rows().getFirst();
        assertEquals(2, buttons.size());
        assertEquals("Это я", buttons.getFirst().text());
        assertEquals("Не я", buttons.getLast().text());
        assertEquals(Emoji.CHECK, buttons.getFirst().emoji().orElseThrow());
        assertEquals(Emoji.CROSS, buttons.getLast().emoji().orElseThrow());
    }

    @Test
    void confirmedLoginHasFormattedReply() {
        login.request(PLAYER, IP);
        var result = login.handle(new CallbackContext(USER, USER, 300, button(0)));
        Reply reply = result.update().orElseThrow();
        assertTrue(reply.text().contains("ВХОД ПОДТВЕРЖДЁН"));
        assertTrue(reply.text().contains(Emoji.CHECK.html()));
        assertTrue(reply.text().contains("<code>" + IP + "</code>"));
        assertTrue(reply.keyboard().isEmpty());
    }

    @Test
    void deniedLoginHasFormattedReply() {
        login.request(PLAYER, IP);
        var result = login.handle(new CallbackContext(USER, USER, 300, button(1)));
        Reply reply = result.update().orElseThrow();
        assertTrue(reply.text().contains("ВХОД ОТКЛОНЁН"));
        assertTrue(reply.text().contains(Emoji.CROSS.html()));
        assertTrue(reply.text().contains("/admins"));
        assertTrue(reply.text().contains("<blockquote>"));
        assertTrue(reply.keyboard().isEmpty());
    }

    @Test
    void describesMissingAttempt() {
        assertEquals("<i>Запросов на вход пока нет.</i>", login.describeAttempt(USER));
    }

    @Test
    void describesPendingAttemptInMoscowTime() {
        login.request(PLAYER, IP);
        String text = login.describeAttempt(USER);
        assertTrue(text.contains("Ожидает подтверждения"));
        assertTrue(text.contains("10.12.2026 03:00:00 МСК"));
        assertTrue(text.contains(Emoji.TIMER.html()));
        assertTrue(text.contains("<code>" + IP + "</code>"));
        assertTrue(text.contains(attempts.findByPlayer(PLAYER).orElseThrow().requestId().toString()));
    }

    @Test
    void describesConfirmedAttempt() {
        login.request(PLAYER, IP);
        press(USER, button(0));
        String text = login.describeAttempt(USER);
        assertTrue(text.contains("Подтверждён"));
        assertTrue(text.contains(Emoji.CHECK.html()));
    }

    @Test
    void describesDeniedAttempt() {
        login.request(PLAYER, IP);
        press(USER, button(1));
        String text = login.describeAttempt(USER);
        assertTrue(text.contains("Отклонён"));
        assertTrue(text.contains(Emoji.CROSS.html()));
    }

    @Test
    void describesExpiredAttempt() {
        login.request(PLAYER, IP);
        clock.advance(LoginAttempt.LIFETIME);
        String text = login.describeAttempt(USER);
        assertTrue(text.contains("Запрос недействителен"));
        assertTrue(text.contains(Emoji.WARNING.html()));
    }
}
