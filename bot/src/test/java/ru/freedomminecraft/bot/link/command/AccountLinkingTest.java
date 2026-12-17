package ru.freedomminecraft.bot.link.command;

import java.time.Duration;
import java.time.Instant;
import java.util.Random;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import ru.freedomminecraft.bot.ui.callback.CallbackContext;
import ru.freedomminecraft.bot.ui.callback.CallbackHandler;
import ru.freedomminecraft.bot.ui.callback.CallbackResult;
import ru.freedomminecraft.bot.ui.command.CommandContext;
import ru.freedomminecraft.bot.ui.dialog.DialogSessions;
import ru.freedomminecraft.bot.link.AttemptLimiter;
import ru.freedomminecraft.bot.testutil.MutableClock;
import ru.freedomminecraft.bot.link.account.AccountLink;
import ru.freedomminecraft.bot.link.account.InMemoryLinkRepository;
import ru.freedomminecraft.bot.link.account.LinkRepository;
import ru.freedomminecraft.bot.link.code.InMemoryLinkCodeRepository;
import ru.freedomminecraft.bot.link.code.LinkCode;
import ru.freedomminecraft.bot.link.code.LinkCodeGenerator;
import ru.freedomminecraft.bot.link.code.LinkCodes;
import ru.freedomminecraft.bot.ui.reply.InlineButton;
import ru.freedomminecraft.bot.ui.reply.Reply;
import ru.freedomminecraft.common.api.link.LinkResult;
import ru.freedomminecraft.bot.ui.format.Emoji;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AccountLinkingTest {
    private static final long ALICE = 1L;
    private static final long BOB = 2L;
    private static final UUID STEVE = UUID.fromString("8667ba71-b85a-4004-af54-457a9734eed7");
    private static final UUID ALEX = UUID.fromString("ec561538-f3fd-461d-aff5-086b22154bce");
    private static final Instant START = Instant.parse("2026-12-07T18:00:00Z");

    private MutableClock clock;
    private LinkRepository links;
    private LinkCodes codes;
    private DialogSessions dialogs;
    private RecordingSender sender;
    private AccountLinking linking;

    @BeforeEach
    void setUp() {
        clock = new MutableClock(START);
        links = new InMemoryLinkRepository();
        codes = new LinkCodes(new InMemoryLinkCodeRepository(), new LinkCodeGenerator(new Random(9)), clock);
        dialogs = new DialogSessions();
        sender = new RecordingSender();
        linking = new AccountLinking(links, codes, dialogs, sender, clock, new AttemptLimiter(clock));
    }

    /** Данные кнопки из последнего отправленного вопроса (без "link:"): 0 — «Да», 1 — «Нет». */
    private String buttonData(int index) {
        InlineButton button = sender.sent.getLast().reply().keyboard().orElseThrow().rows().getFirst().get(index);
        return button.callbackData().substring((AccountLinking.PREFIX + CallbackHandler.SEPARATOR).length());
    }

    private CallbackResult press(long userId, String payload) {
        return linking.handle(new CallbackContext(userId, userId, 300, payload));
    }

    @Test
    void validCodeAsksOwnerForConfirmation() {
        LinkCode code = codes.issue(ALICE).code();

        assertEquals(LinkResult.CONFIRM_SENT, linking.request(code, STEVE, "Steve"));

        assertEquals(ALICE, sender.sent.getLast().chatId());
        assertEquals(AccountLinking.question(STEVE, "Steve"), sender.sent.getLast().reply());
        assertInstanceOf(WaitingForConfirmation.class, dialogs.current(ALICE).orElseThrow());
    }

    @Test
    void codeWorksOnlyOnce() {
        LinkCode code = codes.issue(ALICE).code();
        linking.request(code, STEVE, "Steve");

        assertEquals(LinkResult.INVALID_CODE, linking.request(code, ALEX, "Alex"));
    }

    @Test
    void unknownCodeIsInvalid() {
        assertEquals(LinkResult.INVALID_CODE, linking.request(new LinkCode("AAAAAA"), STEVE, "Steve"));
        assertTrue(sender.sent.isEmpty());
    }

    @Test
    void expiredCodeIsInvalid() {
        LinkCode code = codes.issue(ALICE).code();
        clock.advance(LinkCodes.LIFETIME);

        assertEquals(LinkResult.INVALID_CODE, linking.request(code, STEVE, "Steve"));
    }

    @Test
    void linkedAccountCannotBeLinkedAgain() {
        links.save(new AccountLink(BOB, STEVE, "Steve", START));
        LinkCode code = codes.issue(ALICE).code();

        assertEquals(LinkResult.ALREADY_LINKED, linking.request(code, STEVE, "Steve"));
        assertTrue(sender.sent.isEmpty());
    }

    @Test
    void yesSavesLink() {
        linking.request(codes.issue(ALICE).code(), STEVE, "Steve");

        CallbackResult result = press(ALICE, buttonData(0));

        assertEquals(AccountLinking.linked("Steve"), result.update().orElseThrow().text());
        assertEquals(STEVE, links.findByUser(ALICE).orElseThrow().playerId());
        assertTrue(dialogs.current(ALICE).isEmpty());
    }

    @Test
    void noDoesNotSaveLink() {
        linking.request(codes.issue(ALICE).code(), STEVE, "Steve");

        CallbackResult result = press(ALICE, buttonData(1));

        assertEquals(AccountLinking.DECLINED, result.update().orElseThrow().text());
        assertTrue(links.findByUser(ALICE).isEmpty());
        assertTrue(dialogs.current(ALICE).isEmpty());
    }

    @Test
    void lateYesDoesNotSaveLink() {
        linking.request(codes.issue(ALICE).code(), STEVE, "Steve");
        clock.advance(LinkCodes.LIFETIME);

        CallbackResult result = press(ALICE, buttonData(0));

        assertEquals(AccountLinking.TIME_IS_OUT, result.update().orElseThrow().text());
        assertTrue(links.findByUser(ALICE).isEmpty());
    }

    @Test
    void yesJustBeforeDeadlineWorks() {
        linking.request(codes.issue(ALICE).code(), STEVE, "Steve");
        clock.advance(LinkCodes.LIFETIME.minus(Duration.ofSeconds(1)));

        press(ALICE, buttonData(0));

        assertTrue(links.findByUser(ALICE).isPresent());
    }

    @Test
    void buttonOfOldQuestionIsOutdated() {
        linking.request(codes.issue(ALICE).code(), STEVE, "Steve");
        String oldYes = buttonData(0);
        linking.request(codes.issue(ALICE).code(), ALEX, "Alex");

        CallbackResult result = press(ALICE, oldYes);

        assertEquals(AccountLinking.OUTDATED, result.notice().orElseThrow());
        assertTrue(links.findByUser(ALICE).isEmpty());
    }

    @Test
    void someoneElseCannotPressButton() {
        linking.request(codes.issue(ALICE).code(), STEVE, "Steve");

        CallbackResult result = press(BOB, buttonData(0));

        assertEquals(AccountLinking.OUTDATED, result.notice().orElseThrow());
        assertTrue(links.findByUser(BOB).isEmpty());
    }

    @Test
    void accountTakenWhileWaitingIsReported() {
        linking.request(codes.issue(ALICE).code(), STEVE, "Steve");
        links.save(new AccountLink(BOB, STEVE, "Steve", START));

        CallbackResult result = press(ALICE, buttonData(0));

        assertEquals(AccountLinking.TAKEN, result.update().orElseThrow().text());
    }

    @Test
    void groupCannotDisplayOrAnswerPrivateConfirmation() {
        linking.request(codes.issue(ALICE).code(), STEVE, "Steve");
        var waiting = dialogs.current(ALICE).orElseThrow();
        Reply reply = waiting.onText(new CommandContext(-100, ALICE, "привет"));

        assertTrue(reply.keyboard().isEmpty());
        assertTrue(reply.text().contains(LinkCommand.PRIVATE_ONLY));
        for (int index = 0; index < 2; index++) {
            var result = linking.handle(new CallbackContext(-100, ALICE, 300, buttonData(index)));
            assertEquals(CallbackResult.notice(LinkCommand.PRIVATE_ONLY), result);
            assertEquals(waiting, dialogs.current(ALICE).orElseThrow());
            assertTrue(links.findByUser(ALICE).isEmpty());
        }
        press(ALICE, buttonData(0));
        assertEquals(STEVE, links.findByUser(ALICE).orElseThrow().playerId());
    }

    @Test
    void textWhileWaitingRepeatsQuestion() {
        linking.request(codes.issue(ALICE).code(), STEVE, "Steve");

        Reply reply = dialogs.current(ALICE).orElseThrow().onText(new CommandContext(ALICE, ALICE, "привет"));

        assertEquals(AccountLinking.question(STEVE, "Steve"), reply);
    }

    @Test
    void codeInAnyCaseWorks() {
        LinkCode code = codes.issue(ALICE).code();

        assertEquals(LinkResult.CONFIRM_SENT, linking.request(" " + code.value().toLowerCase() + " ", STEVE, "Steve"));
    }

    @Test
    void malformedCodeIsInvalid() {
        assertEquals(LinkResult.INVALID_CODE, linking.request("O0O", STEVE, "Steve"));
    }

    @Test
    void fiveWrongCodesBlockPlayer() {
        LinkCode code = codes.issue(ALICE).code();
        for (int i = 0; i < AttemptLimiter.MAX_FAILURES; i++) {
            linking.request("AAAAAA", STEVE, "Steve");
        }

        assertEquals(LinkResult.TOO_MANY_ATTEMPTS, linking.request(code, STEVE, "Steve"));
        assertTrue(sender.sent.isEmpty());
    }

    @Test
    void blockDoesNotAffectOtherPlayers() {
        for (int i = 0; i < AttemptLimiter.MAX_FAILURES; i++) {
            linking.request("AAAAAA", STEVE, "Steve");
        }

        assertEquals(LinkResult.CONFIRM_SENT, linking.request(codes.issue(ALICE).code(), ALEX, "Alex"));
    }

    @Test
    void confirmationHasPremiumButtons() {
        Reply reply = AccountLinking.question(STEVE, "Steve");
        var buttons = reply.keyboard().orElseThrow().rows().getFirst();

        assertEquals(Emoji.CHECK, buttons.getFirst().emoji().orElseThrow());
        assertEquals(Emoji.CROSS, buttons.getLast().emoji().orElseThrow());
        assertEquals("Привязать", buttons.getFirst().text());
        assertEquals("Отклонить", buttons.getLast().text());
    }

    @Test
    void confirmationEscapesNickname() {
        Reply reply = AccountLinking.question(STEVE, "<Steve>");

        assertTrue(reply.text().contains("<b>&lt;Steve&gt;</b>"));
        assertTrue(reply.text().contains("<blockquote>"));
    }
}
