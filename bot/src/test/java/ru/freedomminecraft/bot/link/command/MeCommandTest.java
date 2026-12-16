package ru.freedomminecraft.bot.link.command;

import java.time.Instant;
import java.time.Clock;
import java.time.ZoneOffset;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import ru.freedomminecraft.bot.ui.callback.CallbackContext;
import ru.freedomminecraft.bot.ui.callback.CallbackResult;
import ru.freedomminecraft.bot.ui.command.TestContext;
import ru.freedomminecraft.bot.link.account.AccountLink;
import ru.freedomminecraft.bot.link.account.InMemoryLinkRepository;
import ru.freedomminecraft.bot.link.account.LinkRepository;
import ru.freedomminecraft.bot.ui.reply.InlineButton;
import ru.freedomminecraft.bot.ui.reply.Reply;
import ru.freedomminecraft.bot.login.LoginConfirmation;
import ru.freedomminecraft.bot.login.InMemoryLoginAttemptRepository;
import ru.freedomminecraft.bot.login.InMemoryTrustedIpRepository;
import ru.freedomminecraft.bot.privacy.InMemoryConsentRepository;
import ru.freedomminecraft.bot.ui.format.Emoji;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MeCommandTest {
    private static final long USER = TestContext.USER_ID;
    private static final long STRANGER = USER + 1;
    private static final UUID STEVE = UUID.fromString("8667ba71-b85a-4004-af54-457a9734eed7");
    /** 21:30 по UTC — это уже 00:30 следующего дня по Москве. */
    private static final Instant LINKED_AT = Instant.parse("2026-12-07T21:30:00Z");

    private LinkRepository links;
    private MeCommand me;
    private AccountLink link;

    @BeforeEach
    void setUp() {
        links = new InMemoryLinkRepository();

        var login = new LoginConfirmation(
            links,
            new InMemoryConsentRepository(),
            new InMemoryTrustedIpRepository(),
            new InMemoryLoginAttemptRepository(),
            (chat, reply) -> {},
            Clock.fixed(LINKED_AT, ZoneOffset.UTC));

        me = new MeCommand(links, login);

        link = new AccountLink(USER, STEVE, "Steve", LINKED_AT);
    }

    private CallbackResult press(long userId, String payload) {
        return me.handle(new CallbackContext(
            userId, userId, 300, payload));
    }

    private String textAfter(CallbackResult result) {
        return result.update().orElseThrow().text();
    }

    @Test
    void notLinkedSuggestsLink() {
        Reply reply = me.execute(TestContext.of(""));

        assertEquals(MeCommand.NOT_LINKED, reply.text());
        var rows = reply.keyboard().orElseThrow().rows();
        assertEquals(2, rows.size());
        assertEquals(new InlineButton(Emoji.LINK, "Привязать аккаунт", "bind:start"), rows.getFirst().getFirst());
        assertEquals("menu:section.ACCOUNT", rows.getLast().getFirst().callbackData());
    }

    @Test
    void linkedShowsNickDateAndUnlinkButton() {
        links.save(link);

        Reply reply = me.execute(TestContext.of(""));

        assertEquals(MeCommand.profile(link), reply.text());
        assertTrue(reply.text().contains("08.12.2026"), "дата по Москве, а не по UTC");
        InlineButton button = reply.keyboard().orElseThrow().rows().getFirst().getFirst();
        assertEquals("me:unlink", button.callbackData());
        assertEquals(Emoji.LINK, button.emoji().orElseThrow());
        assertEquals("Отвязать аккаунт", button.text());
        assertTrue(reply.text().contains(Emoji.PLAYER.html()));
        assertTrue(reply.text().contains(Emoji.CALENDAR.html()));
        assertTrue(reply.text().contains("<b>Steve</b>"));
    }

    @Test
    void unlinkAsksFirst() {
        links.save(link);

        CallbackResult result = press(USER, MeCommand.ASK);

        assertEquals(MeCommand.question("Steve"), textAfter(result));
        assertTrue(links.findByUser(USER).isPresent(), "до «Да» ничего не удаляется");
    }

    @Test
    void yesUnlinks() {
        links.save(link);

        CallbackResult result = press(USER, MeCommand.YES);

        assertEquals(MeCommand.UNLINKED, textAfter(result));
        assertEquals("bind:start", result.update().orElseThrow().keyboard().orElseThrow()
            .rows().getFirst().getFirst().callbackData());
        assertTrue(links.findByUser(USER).isEmpty());
        assertTrue(links.findByPlayer(STEVE).isEmpty());
    }

    @Test
    void secondYesSaysNotLinked() {
        links.save(link);
        press(USER, MeCommand.YES);

        assertEquals(MeCommand.NOT_LINKED, textAfter(press(USER, MeCommand.YES)));
    }

    @Test
    void cancelReturnsCard() {
        links.save(link);

        CallbackResult result = press(USER, MeCommand.NO);

        assertEquals(MeCommand.profile(link), textAfter(result));
        assertEquals(me.execute(TestContext.of("")), result.update().orElseThrow());
        assertTrue(links.findByUser(USER).isPresent());
    }

    @Test
    void strangerCannotUnlinkSomeoneElse() {
        links.save(link);

        CallbackResult result = press(STRANGER, MeCommand.YES);

        assertEquals(MeCommand.NOT_LINKED, textAfter(result));
        assertTrue(links.findByUser(USER).isPresent(), "чужая привязка на месте");
    }

    @Test
    void unknownButtonIsOutdated() {
        assertEquals(MeCommand.OUTDATED, press(USER, "что-то старое").notice().orElseThrow());
    }

    @Test
    void canLinkAgainAfterUnlink() {
        links.save(link);
        press(USER, MeCommand.YES);

        links.save(new AccountLink(USER, STEVE, "Steve", LINKED_AT));

        assertEquals(STEVE, links.findByUser(USER).orElseThrow().playerId());
    }

    @Test
    void unlinkConfirmationHasPremiumButtons() {
        links.save(link);

        Reply reply = press(USER, MeCommand.ASK).update().orElseThrow();
        var buttons = reply.keyboard().orElseThrow().rows().getFirst();

        assertEquals(Emoji.CHECK, buttons.getFirst().emoji().orElseThrow());
        assertEquals(Emoji.CROSS, buttons.getLast().emoji().orElseThrow());
        assertTrue(reply.text().contains("<blockquote>"));
    }
}
