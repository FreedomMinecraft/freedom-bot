package ru.freedomminecraft.bot.command.privacy;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Random;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import ru.freedomminecraft.bot.callback.CallbackContext;
import ru.freedomminecraft.bot.callback.CallbackDispatcher;
import ru.freedomminecraft.bot.callback.CallbackResult;
import ru.freedomminecraft.bot.command.TestContext;
import ru.freedomminecraft.bot.privacy.ConsentRepository;
import ru.freedomminecraft.bot.privacy.InMemoryConsentRepository;
import ru.freedomminecraft.bot.dialog.DialogSessions;
import ru.freedomminecraft.bot.link.account.AccountLink;
import ru.freedomminecraft.bot.link.code.InMemoryLinkCodeRepository;
import ru.freedomminecraft.bot.link.account.InMemoryLinkRepository;
import ru.freedomminecraft.bot.link.code.LinkCodeGenerator;
import ru.freedomminecraft.bot.link.code.LinkCodes;
import ru.freedomminecraft.bot.link.account.LinkRepository;
import ru.freedomminecraft.bot.privacy.PersonalData;
import ru.freedomminecraft.bot.reply.InlineButton;
import ru.freedomminecraft.bot.reply.Reply;
import ru.freedomminecraft.bot.subscription.InMemorySubscriptionRepository;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class DeleteDataCommandTest {
    private static final long USER = TestContext.USER_ID;
    private static final Instant NOW = Instant.parse("2026-12-08T10:00:00Z");

    private ConsentRepository consents;
    private LinkRepository links;
    private DeleteDataCommand command;

    @BeforeEach
    void setUp() {
        consents = new InMemoryConsentRepository();
        links = new InMemoryLinkRepository();
        LinkCodes codes = new LinkCodes(new InMemoryLinkCodeRepository(), new LinkCodeGenerator(new Random(5)),
            Clock.fixed(NOW, ZoneOffset.UTC));
        PersonalData personalData = new PersonalData(consents, new InMemorySubscriptionRepository(),
            links, codes, new DialogSessions());
        command = new DeleteDataCommand(personalData);

        consents.give(USER, NOW);
        links.save(new AccountLink(USER, UUID.randomUUID(), "Steve", NOW));
    }

    private CallbackResult press(String payload) {
        return command.handle(new CallbackContext(TestContext.CHAT_ID, USER, 300, payload));
    }

    @Test
    void commandAsksForConfirmation() {
        Reply reply = command.execute(TestContext.of(""));

        List<InlineButton> buttons = reply.keyboard().orElseThrow().rows().get(0);
        assertEquals(DeleteDataCommand.QUESTION, reply.text());
        assertEquals("deletedata:yes", buttons.get(0).callbackData());
        assertEquals("deletedata:no", buttons.get(1).callbackData());
    }

    @Test
    void commandItselfDeletesNothing() {
        command.execute(TestContext.of(""));

        assertTrue(consents.hasConsent(USER));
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
    }

    @Test
    void noKeepsData() {
        CallbackResult result = press("no");

        assertEquals(DeleteDataCommand.KEPT, result.update().orElseThrow().text());
        assertTrue(consents.hasConsent(USER));
        assertTrue(links.findByUser(USER).isPresent());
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

        callbacks.dispatch(TestContext.CHAT_ID, USER, 300, DeleteDataCommand.askButton().callbackData());
        callbacks.dispatch(TestContext.CHAT_ID, USER, 300, "deletedata:yes");

        assertFalse(consents.hasConsent(USER));
    }
}
