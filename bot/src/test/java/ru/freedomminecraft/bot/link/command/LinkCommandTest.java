package ru.freedomminecraft.bot.link.command;

import java.time.Instant;
import java.util.Random;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import ru.freedomminecraft.bot.ui.command.TestContext;
import ru.freedomminecraft.bot.privacy.command.ConsentCommand;
import ru.freedomminecraft.bot.privacy.ConsentRepository;
import ru.freedomminecraft.bot.privacy.InMemoryConsentRepository;
import ru.freedomminecraft.bot.ui.command.basic.CancelCommand;
import ru.freedomminecraft.bot.ui.dialog.DialogSessions;
import ru.freedomminecraft.bot.testutil.MutableClock;
import ru.freedomminecraft.bot.link.account.AccountLink;
import ru.freedomminecraft.bot.link.account.InMemoryLinkRepository;
import ru.freedomminecraft.bot.link.account.LinkRepository;
import ru.freedomminecraft.bot.link.code.InMemoryLinkCodeRepository;
import ru.freedomminecraft.bot.link.code.LinkCode;
import ru.freedomminecraft.bot.link.code.LinkCodeGenerator;
import ru.freedomminecraft.bot.link.code.LinkCodes;
import ru.freedomminecraft.bot.ui.reply.Reply;
import ru.freedomminecraft.bot.ui.format.Emoji;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LinkCommandTest {
    private static final long USER = TestContext.USER_ID;
    private static final Instant START = Instant.parse("2026-12-07T18:00:00Z");

    private MutableClock clock;
    private LinkRepository links;
    private LinkCodes codes;
    private DialogSessions dialogs;
    private ConsentRepository consents;
    private LinkCommand command;

    @BeforeEach
    void setUp() {
        clock = new MutableClock(START);
        links = new InMemoryLinkRepository();
        codes = new LinkCodes(new InMemoryLinkCodeRepository(), new LinkCodeGenerator(new Random(5)), clock);
        dialogs = new DialogSessions();
        consents = new InMemoryConsentRepository();
        consents.give(USER, START);
        command = new LinkCommand(links, codes, dialogs, consents);
    }

    /** Код, который сейчас ждёт шаг диалога пользователя. */
    private LinkCode codeOf(long userId) {
        WaitingForCode step = (WaitingForCode) dialogs.current(userId).orElseThrow();
        return step.code();
    }

    @Test
    void linkIssuesCodeAndWaitsForIt() {
        Reply reply = command.execute(TestContext.of(""));

        LinkCode code = codeOf(USER);
        assertEquals(LinkCommand.instruction(code), reply.text());
        assertEquals(USER, codes.findActive(code).orElseThrow().userId());
    }

    @Test
    void replyHasCancelButton() {
        Reply reply = command.execute(TestContext.of(""));

        assertEquals(CancelCommand.cancelButton(), reply.keyboard().orElseThrow().rows().get(0).get(0));
    }

    @Test
    void secondLinkReplacesCode() {
        command.execute(TestContext.of(""));
        LinkCode first = codeOf(USER);

        command.execute(TestContext.of(""));
        LinkCode second = codeOf(USER);

        assertTrue(codes.findActive(first).isEmpty());
        assertTrue(codes.findActive(second).isPresent());
    }

    @Test
    void linkedUserGetsNoCode() {
        links.save(new AccountLink(USER, UUID.randomUUID(), "Steve", START));

        Reply reply = command.execute(TestContext.of(""));

        assertEquals(LinkCommand.alreadyLinked("Steve"), reply.text());
        assertTrue(dialogs.current(USER).isEmpty());
    }

    @Test
    void textWhileWaitingRemindsWhereToEnterCode() {
        command.execute(TestContext.of(""));
        LinkCode code = codeOf(USER);

        Reply reply = dialogs.current(USER).orElseThrow().onText(TestContext.of("K7M2QX"));

        assertEquals(WaitingForCode.reminder(code), reply.text());
    }

    @Test
    void textAfterExpirySaysCodeExpired() {
        command.execute(TestContext.of(""));
        clock.advance(LinkCodes.LIFETIME);

        Reply reply = dialogs.current(USER).orElseThrow().onText(TestContext.of("привет"));

        assertEquals(WaitingForCode.EXPIRED, reply.text());
    }

    @Test
    void cancelRemovesCode() {
        command.execute(TestContext.of(""));
        LinkCode code = codeOf(USER);

        assertTrue(dialogs.cancel(USER));

        assertTrue(codes.findActive(code).isEmpty());
    }

    @Test
    void nickIsEscaped() {
        links.save(new AccountLink(USER, UUID.randomUUID(), "<b>", START));

        assertTrue(command.execute(TestContext.of("")).text().contains("&lt;b&gt;"));
    }

    @Test
    void withoutConsentOffersConsent() {
        consents.revoke(USER);

        Reply reply = command.execute(TestContext.of(""));

        assertEquals(ConsentCommand.offer(), reply);
    }

    @Test
    void withoutConsentNoCodeIsIssued() {
        consents.revoke(USER);

        command.execute(TestContext.of(""));

        assertTrue(dialogs.current(USER).isEmpty());
    }

    @Test
    void instructionHasFormattedCodeAndLifetime() {
        Reply reply = command.execute(TestContext.of(""));
        LinkCode code = codeOf(USER);

        assertTrue(reply.text().contains(Emoji.LINK.html()));
        assertTrue(reply.text().contains(Emoji.TIMER.html()));
        assertTrue(reply.text().contains(
            "<code>/tglink " + code.value() + "</code>"
        ));
        assertTrue(reply.text().contains(
            LinkCodes.LIFETIME.toMinutes() + " минут"
        ));
        assertTrue(reply.text().contains("<blockquote>"));
    }
}
