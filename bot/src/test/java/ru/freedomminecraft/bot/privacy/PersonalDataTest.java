package ru.freedomminecraft.bot.privacy;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Random;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import ru.freedomminecraft.bot.ui.dialog.Dialog;
import ru.freedomminecraft.bot.ui.dialog.DialogSessions;
import ru.freedomminecraft.bot.link.account.AccountLink;
import ru.freedomminecraft.bot.link.code.InMemoryLinkCodeRepository;
import ru.freedomminecraft.bot.link.account.InMemoryLinkRepository;
import ru.freedomminecraft.bot.link.code.LinkCodeGenerator;
import ru.freedomminecraft.bot.link.code.LinkCodes;
import ru.freedomminecraft.bot.link.account.LinkRepository;
import ru.freedomminecraft.bot.link.code.PendingCode;
import ru.freedomminecraft.bot.news.NewsCategory;
import ru.freedomminecraft.bot.ui.reply.Reply;
import ru.freedomminecraft.bot.news.subscription.InMemorySubscriptionRepository;
import ru.freedomminecraft.bot.news.subscription.SubscriptionRepository;
import ru.freedomminecraft.bot.login.InMemoryTrustedIpRepository;
import ru.freedomminecraft.bot.login.TrustedIpRepository;
import ru.freedomminecraft.bot.login.LoginConfirmation;
import ru.freedomminecraft.bot.login.InMemoryLoginAttemptRepository;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class PersonalDataTest {
    private static final long USER = 200L;
    private static final long OTHER = 300L;
    private static final Instant NOW = Instant.parse("2026-12-08T10:00:00Z");
    private static final UUID STEVE = UUID.fromString("8667ba71-b85a-4004-af54-457a9734eed7");

    private ConsentRepository consents;
    private SubscriptionRepository subscriptions;
    private LinkRepository links;
    private LinkCodes codes;
    private DialogSessions dialogs;
    private PersonalData personalData;
    private TrustedIpRepository trustedIps;

    @BeforeEach
    void setUp() {
        consents = new InMemoryConsentRepository();
        subscriptions = new InMemorySubscriptionRepository();
        links = new InMemoryLinkRepository();

        Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);

        codes = new LinkCodes(
            new InMemoryLinkCodeRepository(),
            new LinkCodeGenerator(new Random(5)), clock);

        dialogs = new DialogSessions();
        trustedIps = new InMemoryTrustedIpRepository();

        var login = new LoginConfirmation(
            links, consents, trustedIps,
            new InMemoryLoginAttemptRepository(),
            (chat, reply) -> {}, clock);

        personalData = new PersonalData(
            consents, subscriptions, links,
            codes, dialogs, trustedIps, login);
    }

    private void fillData(long userId) {
        consents.give(userId, NOW);
        subscriptions.subscribe(userId, NewsCategory.EVENT);
        subscriptions.subscribe(userId, NewsCategory.IMPORTANT);
        links.save(new AccountLink(userId, UUID.randomUUID(), "Steve", NOW));
    }

    @Test
    void describeShowsEverything() {
        consents.give(USER, NOW);
        subscriptions.subscribe(USER, NewsCategory.EVENT);
        links.save(new AccountLink(USER, STEVE, "Steve", NOW));

        String text = personalData.describe(USER);

        assertTrue(text.contains("Telegram ID: <code>200</code>"));
        assertTrue(text.contains("Согласие на обработку: <b>дано</b>"));
        assertTrue(text.contains("Подписки: Ивенты"));
        assertTrue(text.contains("<b>Steve</b>"));
        assertTrue(text.contains("UUID: <code>" + STEVE + "</code>"));
    }

    @Test
    void showsLatestLoginAndPrivacyPolicy() {
        String text = personalData.describe(USER);

        assertTrue(text.contains("<b>ПОСЛЕДНИЙ ЗАПРОС ВХОДА</b>"));
        assertTrue(text.contains("Запросов на вход пока нет."));
        assertTrue(text.contains("Политика обработки данных</a>"));
    }

    @Test
    void describeNewUser() {
        String text = personalData.describe(USER);

        assertTrue(text.contains("Согласие на обработку: <b>не дано</b>"));
        assertTrue(text.contains("Подписки: нет"));
        assertTrue(text.contains("Игровой аккаунт: не привязан"));
    }

    @Test
    void describeEscapesNick() {
        links.save(new AccountLink(USER, STEVE, "<b>", NOW));

        assertTrue(personalData.describe(USER).contains("&lt;b&gt;"));
    }

    @Test
    void deleteAllRemovesEverything() {
        fillData(USER);

        personalData.deleteAll(USER);

        assertFalse(consents.hasConsent(USER));
        assertTrue(subscriptions.categoriesOf(USER).isEmpty());
        assertTrue(links.findByUser(USER).isEmpty());
    }

    @Test
    void deleteAllRemovesLinkCode() {
        PendingCode pending = codes.issue(USER);

        personalData.deleteAll(USER);

        assertTrue(codes.findActive(pending.code()).isEmpty());
    }

    @Test
    void deleteAllCancelsDialog() {
        Dialog step = context -> Reply.of("ждём");
        dialogs.moveTo(USER, step);

        personalData.deleteAll(USER);

        assertTrue(dialogs.current(USER).isEmpty());
    }

    @Test
    void deleteAllKeepsOtherUsers() {
        fillData(USER);
        fillData(OTHER);

        personalData.deleteAll(USER);

        assertTrue(consents.hasConsent(OTHER));
        assertFalse(subscriptions.categoriesOf(OTHER).isEmpty());
        assertTrue(links.findByUser(OTHER).isPresent());
    }

    @Test
    void deleteAllForUserWithoutDataDoesNothingBad() {
        personalData.deleteAll(USER);

        assertFalse(consents.hasConsent(USER));
    }

    @Test
    void describeShowsOnlyOwnTrustedIps() {
        trustedIps.remember(USER, STEVE, "192.0.2.10");
        trustedIps.remember(OTHER, STEVE, "192.0.2.20");

        String text = personalData.describe(USER);

        assertTrue(text.contains("Подтверждённые IP"));
        assertTrue(text.contains("<code>192.0.2.10</code>"));
        assertFalse(text.contains("192.0.2.20"));
    }

    @Test
    void describeWithoutTrustedIpsShowsNone() {
        assertTrue(personalData.describe(USER).contains("Подтверждённые IP: нет"));
    }

    @Test
    void deleteAllRemovesTrustedIpsEvenWithoutLink() {
        trustedIps.remember(USER, STEVE, "192.0.2.10");
        trustedIps.remember(OTHER, STEVE, "192.0.2.20");

        personalData.deleteAll(USER);

        assertTrue(trustedIps.findByUser(USER).isEmpty());
        assertTrue(trustedIps.isTrusted(OTHER, STEVE, "192.0.2.20"));
    }
}
