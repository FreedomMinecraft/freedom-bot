package ru.freedomminecraft.bot.privacy.command;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Random;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import ru.freedomminecraft.bot.ui.callback.CallbackContext;
import ru.freedomminecraft.bot.ui.callback.CallbackDispatcher;
import ru.freedomminecraft.bot.ui.callback.CallbackResult;
import ru.freedomminecraft.bot.ui.command.TestContext;
import ru.freedomminecraft.bot.ui.command.CommandContext;
import ru.freedomminecraft.bot.privacy.ConsentRepository;
import ru.freedomminecraft.bot.privacy.InMemoryConsentRepository;
import ru.freedomminecraft.bot.ui.dialog.DialogSessions;
import ru.freedomminecraft.bot.link.account.AccountLink;
import ru.freedomminecraft.bot.link.code.InMemoryLinkCodeRepository;
import ru.freedomminecraft.bot.link.account.InMemoryLinkRepository;
import ru.freedomminecraft.bot.link.code.LinkCodeGenerator;
import ru.freedomminecraft.bot.link.code.LinkCodes;
import ru.freedomminecraft.bot.link.account.LinkRepository;
import ru.freedomminecraft.bot.privacy.PersonalData;
import ru.freedomminecraft.bot.ui.format.Emoji;
import ru.freedomminecraft.bot.ui.reply.InlineButton;
import ru.freedomminecraft.bot.ui.reply.Reply;
import ru.freedomminecraft.bot.news.subscription.InMemorySubscriptionRepository;
import ru.freedomminecraft.bot.login.InMemoryTrustedIpRepository;
import ru.freedomminecraft.bot.login.LoginConfirmation;
import ru.freedomminecraft.bot.login.InMemoryLoginAttemptRepository;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class DeleteDataCommandTest {
    private static final long USER = TestContext.USER_ID;
    private static final Instant NOW = Instant.parse("2026-12-08T10:00:00Z");

    private ConsentRepository consents;
    private LinkRepository links;
    private DeleteDataCommand command;
    private InMemoryTrustedIpRepository trustedIps;

    @BeforeEach
    void setUp() {
        consents = new InMemoryConsentRepository();
        links = new InMemoryLinkRepository();

        Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);

        LinkCodes codes = new LinkCodes(
            new InMemoryLinkCodeRepository(),
            new LinkCodeGenerator(new Random(5)), clock);

        trustedIps = new InMemoryTrustedIpRepository();

        var login = new LoginConfirmation(
            links, consents, trustedIps,
            new InMemoryLoginAttemptRepository(),
            (chat, reply) -> {}, clock);

        PersonalData personalData = new PersonalData(
            consents, new InMemorySubscriptionRepository(),
            links, codes, new DialogSessions(), trustedIps, login);

        command = new DeleteDataCommand(personalData);

        consents.give(USER, NOW);

        links.save(new AccountLink(
            USER, UUID.randomUUID(), "Steve", NOW));

        trustedIps.remember(
            USER,
            links.findByUser(USER).orElseThrow().playerId(),
            "192.0.2.10");
    }

    private CallbackResult press(String payload) {
        return command.handle(new CallbackContext(
            USER, USER, 300, payload));
    }

    @Test
    void commandAsksForConfirmation() {
        Reply reply = command.execute(new CommandContext(USER, USER, ""));

        List<InlineButton> buttons = reply.keyboard().orElseThrow().rows().get(0);
        assertEquals(DeleteDataCommand.QUESTION, reply.text());
        assertEquals("deletedata:yes", buttons.get(0).callbackData());
        assertEquals("deletedata:no", buttons.get(1).callbackData());
    }

    @Test
    void confirmationWarnsAboutIrreversibleDeletion() {
        Reply reply = press("ask").update().orElseThrow();
        var buttons = reply.keyboard().orElseThrow().rows().getFirst();

        assertTrue(reply.text().contains("<blockquote>Восстановить эти данные нельзя."));
        assertEquals("Удалить данные", buttons.getFirst().text());
        assertEquals(Emoji.TRASH, buttons.getFirst().emoji().orElseThrow());
        assertEquals("Отмена", buttons.getLast().text());
        assertEquals(Emoji.CROSS, buttons.getLast().emoji().orElseThrow());
    }

    @Test
    void resultRemovesConfirmationButtons() {
        var kept = press("no").update().orElseThrow().keyboard().orElseThrow();
        assertEquals(List.of(List.of(new InlineButton(Emoji.BACK, "Назад", "menu:mydata"))), kept.rows());
        press("ask");
        var deleted = press("yes").update().orElseThrow().keyboard().orElseThrow();
        assertEquals(List.of(List.of(new InlineButton(Emoji.BACK, "Назад", "menu:section.MAIN"))), deleted.rows());
    }

    @Test
    void commandItselfDeletesNothing() {
        command.execute(new CommandContext(USER, USER, ""));

        assertTrue(consents.hasConsent(USER));
        assertFalse(trustedIps.findByUser(USER).isEmpty());
    }

    @Test
    void askButtonOpensConfirmation() {
        CallbackResult result = press("ask");

        assertEquals(DeleteDataCommand.QUESTION, result.update().orElseThrow().text());
        assertTrue(consents.hasConsent(USER));
    }

    @Test
    void yesDeletesData() {
        CallbackResult result = press("yes");

        assertEquals(DeleteDataCommand.DELETED, result.update().orElseThrow().text());
        assertFalse(consents.hasConsent(USER));
        assertTrue(links.findByUser(USER).isEmpty());
        assertTrue(trustedIps.findByUser(USER).isEmpty());
    }

    @Test
    void noKeepsData() {
        CallbackResult result = press("no");

        assertEquals(DeleteDataCommand.KEPT, result.update().orElseThrow().text());
        assertTrue(consents.hasConsent(USER));
        assertTrue(links.findByUser(USER).isPresent());
        assertFalse(trustedIps.findByUser(USER).isEmpty());
    }

    @Test
    void unknownButtonIsOutdated() {
        CallbackResult result = press("nope");

        assertEquals(DeleteDataCommand.OUTDATED, result.notice().orElseThrow());
        assertTrue(consents.hasConsent(USER));
    }

    @Test
    void wholeChainThroughCallbackDispatcher() {
        CallbackDispatcher callbacks = new CallbackDispatcher();
        callbacks.register(command);

        callbacks.dispatch(USER, USER, 300,
            DeleteDataCommand.askButton().callbackData());
        callbacks.dispatch(USER, USER, 300,
            "deletedata:yes");

        assertFalse(consents.hasConsent(USER));
    }

    @Test
    void groupChatCannotDeleteData() {
        Reply reply = command.execute(new CommandContext(-100L, USER, ""));

        assertEquals(Emoji.LOCK.html() + " • Откройте /deletedata в личном чате с ботом.", reply.text());
        assertFalse(trustedIps.findByUser(USER).isEmpty());
    }

    @Test
    void oldGroupButtonCannotDeleteData() {
        CallbackResult result = command.handle(new CallbackContext(-100L, USER, 300, "yes"));

        assertTrue(result.notice().isPresent());
        assertFalse(trustedIps.findByUser(USER).isEmpty());
    }
}
