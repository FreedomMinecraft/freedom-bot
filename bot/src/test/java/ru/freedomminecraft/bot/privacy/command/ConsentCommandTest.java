package ru.freedomminecraft.bot.privacy.command;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import ru.freedomminecraft.bot.privacy.ConsentRepository;
import ru.freedomminecraft.bot.privacy.InMemoryConsentRepository;
import ru.freedomminecraft.bot.ui.callback.CallbackContext;
import ru.freedomminecraft.bot.ui.callback.CallbackDispatcher;
import ru.freedomminecraft.bot.ui.callback.CallbackResult;
import ru.freedomminecraft.bot.ui.command.CommandRegistry;
import ru.freedomminecraft.bot.ui.command.MenuSection;
import ru.freedomminecraft.bot.ui.command.TestContext;
import ru.freedomminecraft.bot.ui.command.basic.HelpCommand;
import ru.freedomminecraft.bot.ui.format.Emoji;
import ru.freedomminecraft.bot.ui.menu.MainMenu;
import ru.freedomminecraft.bot.ui.reply.InlineButton;
import ru.freedomminecraft.bot.ui.reply.Reply;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class ConsentCommandTest {
    private static final long USER = TestContext.USER_ID;
    private static final Instant NOW = Instant.parse("2026-12-08T10:00:00Z");

    private ConsentRepository consents;
    private ConsentCommand command;

    @BeforeEach
    void setUp() {
        consents = new InMemoryConsentRepository();
        command = new ConsentCommand(consents, Clock.fixed(NOW, ZoneOffset.UTC));
    }

    private CallbackResult press(String payload) {
        return command.handle(new CallbackContext(TestContext.CHAT_ID, USER, 300, payload));
    }

    @Test
    void nameIsConsent() {
        assertEquals("consent", command.name());
    }

    @Test
    void withoutConsentShowsOfferWithAgreeButton() {
        Reply reply = command.execute(TestContext.of(""));

        InlineButton agree = reply.keyboard().orElseThrow().rows().get(0).get(0);
        assertEquals("consent:yes", agree.callbackData());
        assertTrue(reply.text().contains(ConsentCommand.POLICY_URL));
    }

    @Test
    void offerListsStoredData() {
        String text = ConsentCommand.offer().text();

        assertTrue(text.contains("Telegram ID"));
        assertTrue(text.contains("UUID"));
    }

    @Test
    void agreeButtonSavesConsent() {
        CallbackResult result = press("yes");

        assertTrue(consents.hasConsent(USER));
        assertEquals(ConsentCommand.GIVEN, result.update().orElseThrow().text());
        var rows = result.update().orElseThrow().keyboard().orElseThrow().rows();
        assertEquals("bind:start", rows.getFirst().getFirst().callbackData());
        assertEquals("menu:section.ACCOUNT", rows.getLast().getFirst().callbackData());
    }

    @Test
    void withConsentSaysAlreadyGiven() {
        consents.give(USER, NOW);

        Reply reply = command.execute(TestContext.of(""));

        assertEquals(ConsentCommand.ALREADY_GIVEN, reply.text());
        assertTrue(reply.keyboard().isEmpty());
    }

    @Test
    void unknownButtonIsOutdated() {
        CallbackResult result = press("nope");

        assertEquals(ConsentCommand.OUTDATED, result.notice().orElseThrow());
        assertFalse(consents.hasConsent(USER));
    }

    @Test
    void agreeButtonWorksThroughCallbackDispatcher() {
        CallbackDispatcher callbacks = new CallbackDispatcher();
        callbacks.register(command);
        String data = ConsentCommand.offer().keyboard().orElseThrow().rows().get(0).get(0).callbackData();

        callbacks.dispatch(TestContext.CHAT_ID, USER, 300, data);

        assertTrue(consents.hasConsent(USER));
    }

    @Test
    void buttonIsInAccountSection() {
        assertTrue(command.button().isPresent());
        assertEquals(MenuSection.ACCOUNT, command.section());
    }

    @Test
    void appearsInHelpAutomatically() {
        CommandRegistry registry = new CommandRegistry();
        registry.register(new HelpCommand(registry));
        registry.register(command);

        String help = registry.find("help").get().execute(TestContext.of("")).text();

        assertTrue(help.contains("/consent — Согласие на обработку данных"));
    }

    @Test
    void consentOfferHasPremiumButtonAndFormatting() {
        Reply reply = ConsentCommand.offer();
        var button = reply.keyboard().orElseThrow().rows().getFirst().getFirst();

        assertEquals(Emoji.CHECK, button.emoji().orElseThrow());
        assertEquals("Дать согласие", button.text());
        assertTrue(reply.text().contains(Emoji.SHIELD.html()));
        assertTrue(reply.text().contains("<blockquote>"));
        assertTrue(reply.text().contains("/deletedata"));
    }
    @Test
    void openingConsentFromMenuHasOneBackButton() {
        CommandRegistry registry = new CommandRegistry();
        registry.register(command);
        MainMenu menu = new MainMenu(registry);
        Reply reply = menu.handle(new CallbackContext(USER, USER, 300, "consent")).update().orElseThrow();
        assertEquals(2, reply.keyboard().orElseThrow().rows().size());
        assertEquals(ConsentCommand.offer(), reply);
    }
}
