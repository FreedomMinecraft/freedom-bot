package ru.freedomminecraft.bot.link.command;

import java.time.Instant;
import java.util.Locale;
import java.util.Random;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import ru.freedomminecraft.bot.ui.callback.CallbackContext;
import ru.freedomminecraft.bot.ui.callback.CallbackHandler;
import ru.freedomminecraft.bot.ui.command.TestContext;
import ru.freedomminecraft.bot.privacy.command.ConsentCommand;
import ru.freedomminecraft.bot.privacy.ConsentRepository;
import ru.freedomminecraft.bot.privacy.InMemoryConsentRepository;
import ru.freedomminecraft.bot.ui.dialog.DialogSessions;
import ru.freedomminecraft.bot.link.AttemptLimiter;
import ru.freedomminecraft.bot.testutil.MutableClock;
import ru.freedomminecraft.bot.link.account.InMemoryLinkRepository;
import ru.freedomminecraft.bot.link.account.LinkRepository;
import ru.freedomminecraft.bot.link.code.InMemoryLinkCodeRepository;
import ru.freedomminecraft.bot.link.code.LinkCodeGenerator;
import ru.freedomminecraft.bot.link.code.LinkCodes;
import ru.freedomminecraft.bot.ui.reply.InlineButton;
import ru.freedomminecraft.bot.ui.reply.Reply;
import ru.freedomminecraft.bot.ui.command.CommandContext;
import ru.freedomminecraft.common.api.link.LinkResult;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Привязка целиком: /link в боте → /tglink в игре (запрос плагина) → кнопка в Telegram.
 * Обе половины работают на общих хранилищах и диалогах, как в Main.
 */
class LinkFlowTest {
    private static final long USER = TestContext.USER_ID;
    private static final UUID STEVE = UUID.fromString("8667ba71-b85a-4004-af54-457a9734eed7");
    private static final Instant START = Instant.parse("2026-12-08T18:00:00Z");

    private LinkRepository links;
    private DialogSessions dialogs;
    private ConsentRepository consents;
    private RecordingSender sender;
    private LinkCommand command;
    private AccountLinking linking;

    @BeforeEach
    void setUp() {
        MutableClock clock = new MutableClock(START);
        links = new InMemoryLinkRepository();
        LinkCodes codes = new LinkCodes(new InMemoryLinkCodeRepository(), new LinkCodeGenerator(new Random(3)), clock);
        dialogs = new DialogSessions();
        consents = new InMemoryConsentRepository();
        consents.give(USER, START);
        sender = new RecordingSender();

        command = new LinkCommand(links, codes, dialogs, consents);
        linking = new AccountLinking(links, codes, dialogs, sender, clock, new AttemptLimiter(clock));
    }

    private String typeLink() {
        command.execute(new CommandContext(USER, USER, ""));
        return ((WaitingForCode) dialogs.current(USER).orElseThrow()).code().value();
    }

    private void press(int index) {
        InlineButton button = sender.sent.getLast().reply().keyboard().orElseThrow().rows().getFirst().get(index);
        String payload = button.callbackData().substring((AccountLinking.PREFIX + CallbackHandler.SEPARATOR).length());
        linking.handle(new CallbackContext(USER, USER, 300, payload));
    }

    @Test
    void fullLinking() {
        String code = typeLink();

        // игрок набрал код в игре маленькими буквами — регистр не важен
        assertEquals(LinkResult.CONFIRM_SENT, linking.request(code.toLowerCase(Locale.ROOT), STEVE, "Steve"));
        assertEquals(USER, sender.sent.getLast().chatId());

        press(0);

        assertEquals(STEVE, links.findByUser(USER).orElseThrow().playerId());
        assertTrue(dialogs.current(USER).isEmpty());
        Reply again = command.execute(new CommandContext(USER, USER, ""));
        assertEquals(LinkCommand.alreadyLinked("Steve"), again.text());
    }

    @Test
    void declineThenLinkAgain() {
        linking.request(typeLink(), STEVE, "Steve");
        press(1);
        assertTrue(links.findByUser(USER).isEmpty());

        assertEquals(LinkResult.CONFIRM_SENT, linking.request(typeLink(), STEVE, "Steve"));
        press(0);
        assertEquals(STEVE, links.findByUser(USER).orElseThrow().playerId());
    }

    @Test
    void onlyNewestCodeWorks() {
        String old = typeLink();
        String fresh = typeLink();

        assertEquals(LinkResult.INVALID_CODE, linking.request(old, STEVE, "Steve"));
        assertEquals(LinkResult.CONFIRM_SENT, linking.request(fresh, STEVE, "Steve"));
    }

    @Test
    void cancelInBotKillsCode() {
        String code = typeLink();
        dialogs.cancel(USER);

        assertEquals(LinkResult.INVALID_CODE, linking.request(code, STEVE, "Steve"));
    }

    @Test
    void consentUnlocksLinking() {
        long newcomer = USER + 1;
        Reply refused = command.execute(new CommandContext(newcomer, newcomer, ""));
        assertEquals(ConsentCommand.offer(), refused);
        assertTrue(dialogs.current(newcomer).isEmpty());

        consents.give(newcomer, START);
        command.execute(new CommandContext(newcomer, newcomer, ""));
        assertTrue(dialogs.current(newcomer).orElseThrow() instanceof WaitingForCode);
    }
}
