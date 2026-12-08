package ru.freedomminecraft.bot.command.privacy;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Random;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import ru.freedomminecraft.bot.command.CommandRegistry;
import ru.freedomminecraft.bot.command.MenuSection;
import ru.freedomminecraft.bot.command.TestContext;
import ru.freedomminecraft.bot.command.basic.HelpCommand;
import ru.freedomminecraft.bot.consent.InMemoryConsentRepository;
import ru.freedomminecraft.bot.dialog.DialogSessions;
import ru.freedomminecraft.bot.link.code.InMemoryLinkCodeRepository;
import ru.freedomminecraft.bot.link.account.InMemoryLinkRepository;
import ru.freedomminecraft.bot.link.code.LinkCodeGenerator;
import ru.freedomminecraft.bot.link.code.LinkCodes;
import ru.freedomminecraft.bot.privacy.PersonalData;
import ru.freedomminecraft.bot.reply.Reply;
import ru.freedomminecraft.bot.subscription.InMemorySubscriptionRepository;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class MyDataCommandTest {
    private PersonalData personalData;
    private MyDataCommand command;

    @BeforeEach
    void setUp() {
        LinkCodes codes = new LinkCodes(new InMemoryLinkCodeRepository(), new LinkCodeGenerator(new Random(5)),
            Clock.fixed(Instant.parse("2026-12-08T10:00:00Z"), ZoneOffset.UTC));
        personalData = new PersonalData(new InMemoryConsentRepository(), new InMemorySubscriptionRepository(),
            new InMemoryLinkRepository(), codes, new DialogSessions());
        command = new MyDataCommand(personalData);
    }

    @Test
    void nameIsMyData() {
        assertEquals("mydata", command.name());
    }

    @Test
    void showsDataOfWhoAsked() {
        Reply reply = command.execute(TestContext.of(""));

        assertEquals(personalData.describe(TestContext.USER_ID), reply.text());
    }

    @Test
    void hasDeleteButton() {
        Reply reply = command.execute(TestContext.of(""));

        assertEquals(DeleteDataCommand.askButton(), reply.keyboard().orElseThrow().rows().get(0).get(0));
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
}
