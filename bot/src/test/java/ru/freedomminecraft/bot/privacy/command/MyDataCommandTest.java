package ru.freedomminecraft.bot.privacy.command;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Random;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import ru.freedomminecraft.bot.ui.command.CommandRegistry;
import ru.freedomminecraft.bot.ui.command.MenuSection;
import ru.freedomminecraft.bot.ui.command.TestContext;
import ru.freedomminecraft.bot.ui.command.basic.HelpCommand;
import ru.freedomminecraft.bot.ui.command.CommandContext;
import ru.freedomminecraft.bot.privacy.InMemoryConsentRepository;
import ru.freedomminecraft.bot.ui.dialog.DialogSessions;
import ru.freedomminecraft.bot.link.code.InMemoryLinkCodeRepository;
import ru.freedomminecraft.bot.link.account.InMemoryLinkRepository;
import ru.freedomminecraft.bot.link.code.LinkCodeGenerator;
import ru.freedomminecraft.bot.link.code.LinkCodes;
import ru.freedomminecraft.bot.privacy.PersonalData;
import ru.freedomminecraft.bot.ui.format.Emoji;
import ru.freedomminecraft.bot.ui.reply.Reply;
import ru.freedomminecraft.bot.news.subscription.InMemorySubscriptionRepository;
import ru.freedomminecraft.bot.login.InMemoryTrustedIpRepository;
import ru.freedomminecraft.bot.login.LoginConfirmation;
import ru.freedomminecraft.bot.login.InMemoryLoginAttemptRepository;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class MyDataCommandTest {
    private PersonalData personalData;
    private MyDataCommand command;
    private InMemoryTrustedIpRepository trustedIps;

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(
            Instant.parse("2026-12-08T10:00:00Z"),
            ZoneOffset.UTC);

        LinkCodes codes = new LinkCodes(
            new InMemoryLinkCodeRepository(),
            new LinkCodeGenerator(new Random(5)), clock);

        trustedIps = new InMemoryTrustedIpRepository();

        var consents = new InMemoryConsentRepository();
        var links = new InMemoryLinkRepository();

        var login = new LoginConfirmation(
            links, consents, trustedIps,
            new InMemoryLoginAttemptRepository(),
            (chat, reply) -> {}, clock);

        personalData = new PersonalData(
            consents, new InMemorySubscriptionRepository(),
            links, codes, new DialogSessions(), trustedIps, login);

        command = new MyDataCommand(personalData);
    }

    @Test
    void nameIsMyData() {
        assertEquals("mydata", command.name());
    }

    @Test
    void showsDataOfWhoAsked() {
        Reply reply = command.execute(new CommandContext(TestContext.USER_ID, TestContext.USER_ID, ""));

        assertEquals(personalData.describe(TestContext.USER_ID), reply.text());
    }

    @Test
    void hasDeleteButton() {
        Reply reply = command.execute(new CommandContext(TestContext.USER_ID, TestContext.USER_ID, ""));

        var button = reply.keyboard().orElseThrow().rows().getFirst().getFirst();
        assertEquals("deletedata:ask", button.callbackData());
        assertEquals("Удалить мои данные", button.text());
        assertEquals(Emoji.TRASH, button.emoji().orElseThrow());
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

        assertTrue(help.contains("/mydata — Какие данные о вас хранит бот"));
    }

    @Test
    void showsTrustedIpInPrivateChat() {
        trustedIps.remember(TestContext.USER_ID, UUID.randomUUID(), "192.0.2.10");

        Reply reply = command.execute(new CommandContext(TestContext.USER_ID, TestContext.USER_ID, ""));

        assertTrue(reply.text().contains("192.0.2.10"));
    }

    @Test
    void groupChatDoesNotExposeTrustedIps() {
        trustedIps.remember(TestContext.USER_ID, UUID.randomUUID(), "192.0.2.10");

        Reply reply = command.execute(new CommandContext(-100L, TestContext.USER_ID, ""));

        assertEquals(Emoji.LOCK.html() + " • Откройте /mydata в личном чате с ботом.", reply.text());
        assertTrue(reply.keyboard().isEmpty());
    }
}
