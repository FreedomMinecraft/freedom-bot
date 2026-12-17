package ru.freedomminecraft.bot.guide.command;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import ru.freedomminecraft.bot.guide.GuideSync;
import ru.freedomminecraft.bot.guide.InMemoryGuideRepository;
import ru.freedomminecraft.bot.link.account.AccountLink;
import ru.freedomminecraft.bot.link.account.InMemoryLinkRepository;
import ru.freedomminecraft.bot.ui.callback.CallbackDispatcher;
import ru.freedomminecraft.bot.ui.callback.CallbackResult;
import ru.freedomminecraft.bot.ui.command.CommandDispatcher;
import ru.freedomminecraft.bot.ui.command.CommandParser;
import ru.freedomminecraft.bot.ui.command.CommandRegistry;
import ru.freedomminecraft.bot.ui.command.basic.CancelCommand;
import ru.freedomminecraft.bot.ui.dialog.DialogSessions;
import ru.freedomminecraft.bot.ui.format.Emoji;
import ru.freedomminecraft.bot.ui.menu.MainMenu;
import ru.freedomminecraft.bot.ui.reply.InlineButton;
import ru.freedomminecraft.bot.ui.reply.Reply;
import ru.freedomminecraft.common.api.guide.ClanSnapshotRequest;
import ru.freedomminecraft.common.api.guide.ClanSnapshotRequest.ClanInfo;

import static org.junit.jupiter.api.Assertions.*;

class ClanDescriptionDialogTest {
    private static final long USER = 42;
    private static final String EDIT = "Изменить описание клана";
    private final UUID leader = UUID.randomUUID();
    private final UUID other = UUID.randomUUID();
    private final UUID clan = UUID.randomUUID();
    private final UUID second = UUID.randomUUID();
    private final InMemoryGuideRepository repository = new InMemoryGuideRepository();
    private final GuideSync guide = new GuideSync(repository);
    private final InMemoryLinkRepository links = new InMemoryLinkRepository();
    private final DialogSessions dialogs = new DialogSessions();
    private final CallbackDispatcher callbacks = new CallbackDispatcher();
    private CommandDispatcher commands;

    private ClanInfo info(UUID id, String tag, UUID owner) {
        return new ClanInfo(id.toString(), tag, owner.toString(), "Alex", List.of("Steve"), 3);
    }

    @BeforeEach
    void setUp() {
        guide.save(new ClanSnapshotRequest(1, List.of(info(clan, "FOX", leader), info(second, "OWL", other))));
        links.save(new AccountLink(USER, leader, "NewNick", Instant.EPOCH));
        var registry = new CommandRegistry();
        var cards = new ClanCommand(guide.clans(), links);
        var edit = new ClanDescriptionCommand(links, repository, dialogs, cards);
        var clans = new ClansCommand(guide.clans());
        registry.register(cards);
        registry.register(clans);
        registry.register(edit);
        registry.register(new CancelCommand(dialogs));
        commands = new CommandDispatcher(new CommandParser(), registry, dialogs);
        callbacks.register(new MainMenu(registry));
        callbacks.register(new GuideCallbacks(new RacesCommand(guide.races()), clans, cards));
        callbacks.register(edit);
    }

    private Reply send(String text) {
        return commands.dispatch(USER, USER, text).orElseThrow();
    }

    private CallbackResult click(String data) {
        return callbacks.dispatch(USER, USER, 1, data);
    }

    private InlineButton button(Reply reply, String label) {
        return reply.keyboard().orElseThrow().rows().stream().flatMap(List::stream)
            .filter(b -> b.text().equals(label)).findFirst().orElseThrow();
    }

    private void assertNoEdit(Reply reply) {
        assertTrue(reply.keyboard().orElseThrow().rows().stream().flatMap(List::stream)
            .noneMatch(b -> b.text().equals(EDIT)));
    }

    private Reply begin() {
        return click(button(send("/clan FOX"), EDIT).callbackData()).update().orElseThrow();
    }

    @Test
    void editAppearsOnlyOnOwnPrivateCard() {
        assertNoEdit(click("menu:section.GUIDE").update().orElseThrow());
        assertNoEdit(send("/clans"));
        assertNoEdit(send("/clan OWL"));
        assertNoEdit(commands.dispatch(-100, USER, "/clan FOX").orElseThrow());
        Reply direct = send("/clan FOX");
        assertEquals(Emoji.PENCIL, button(direct, EDIT).emoji().orElseThrow());
        String open = button(send("/clans"), "FOX").callbackData();
        assertEquals(direct, click(open).update().orElseThrow());
        assertNoEdit(callbacks.dispatch(-100, USER, 1, open).update().orElseThrow());
        links.unlink(USER);
        assertNoEdit(send("/clan FOX"));
        links.save(new AccountLink(USER, other, "Alex", Instant.EPOCH));
        assertNoEdit(send("/clan FOX"));
    }

    @Test
    void forgedOrStaleButtonsCannotStartEditing() {
        String data = button(send("/clan FOX"), EDIT).callbackData();
        assertTrue(callbacks.dispatch(77, 77, 1, data).notice().isPresent());
        assertTrue(callbacks.dispatch(-100, USER, 1, data).notice().isPresent());
        assertTrue(click("clandesc:0." + second).notice().isPresent());
        assertTrue(click("clandesc:bad").notice().isPresent());
        assertTrue(click("clandesc:-1." + clan).notice().isPresent());
        guide.save(new ClanSnapshotRequest(2, List.of(info(clan, "FOX", other))));
        assertTrue(click(data).notice().isPresent());
        assertTrue(dialogs.current(USER).isEmpty());
        assertTrue(dialogs.current(77).isEmpty());
    }

    @Test
    void savesOnlySelectedClanAndReturnsUpdatedCard() {
        guide.save(new ClanSnapshotRequest(2, List.of(info(clan, "FOX", leader), info(second, "OWL", leader))));
        repository.saveDescription(clan, "Было <1>");
        Reply card = click("guide:clan.2." + clan).update().orElseThrow();
        Reply prompt = click(button(card, EDIT).callbackData()).update().orElseThrow();
        assertTrue(prompt.text().contains("Было &lt;1&gt;"));
        assertTrue(prompt.text().contains("1000"));
        Reply saved = send("  Новое <2> & текст  ");
        assertEquals("Новое <2> & текст", repository.findDescriptions().get(clan));
        assertFalse(repository.findDescriptions().containsKey(second));
        assertTrue(saved.text().contains("<blockquote>Новое &lt;2&gt; &amp; текст</blockquote>"));
        assertEquals("guide:clans.2", button(saved, "К списку кланов").callbackData());
        assertTrue(dialogs.current(USER).isEmpty());
        assertTrue(commands.dispatch(USER, USER, "ещё").isEmpty());
    }

    @Test
    void rejectsBlankAndLongInputAndAllowsRetry() {
        begin();
        for (String invalid : List.of("   ", "а".repeat(1001))) {
            assertTrue(send(invalid).text().contains("1000"));
            assertTrue(repository.findDescriptions().isEmpty());
            assertTrue(dialogs.current(USER).isPresent());
        }
        send("а".repeat(1000));
        assertEquals("а".repeat(1000), repository.findDescriptions().get(clan));
    }

    @Test
    void checksLeadershipAgainBeforeSaving() {
        begin();
        guide.save(new ClanSnapshotRequest(2, List.of(info(clan, "FOX", other), info(second, "OWL", leader))));
        assertTrue(send("Текст").text().contains("не сохранено"));
        assertTrue(repository.findDescriptions().isEmpty());
        assertTrue(dialogs.current(USER).isEmpty());
    }

    @Test
    void unlinkedPlayerCannotSave() {
        begin();
        links.unlink(USER);
        send("Текст");
        assertTrue(repository.findDescriptions().isEmpty());
        assertTrue(dialogs.current(USER).isEmpty());
    }

    @Test
    void deletedClanCannotBeEdited() {
        begin();
        guide.save(new ClanSnapshotRequest(2, List.of()));
        send("Текст");
        assertTrue(repository.findDescriptions().isEmpty());
        assertTrue(dialogs.current(USER).isEmpty());
    }

    @Test
    void cancellationIsBoundToOneSession() {
        String first = button(begin(), "Отмена").callbackData();
        assertEquals(send("/clan FOX"), click(first).update().orElseThrow());
        assertTrue(dialogs.current(USER).isEmpty());
        begin();
        assertTrue(click(first).notice().isPresent());
        assertTrue(dialogs.current(USER).isPresent());
        send("/cancel");
        assertTrue(dialogs.current(USER).isEmpty());
        assertTrue(repository.findDescriptions().isEmpty());
    }

    @Test
    void unrelatedMessagesDoNotChangeDescription() {
        begin();
        commands.dispatch(-100, USER, "Текст из группы");
        commands.dispatch(77, 77, "Чужой текст");
        send("/clandesc В обход диалога");
        assertTrue(repository.findDescriptions().isEmpty());
        assertTrue(dialogs.current(USER).isPresent());
        send("Личное сообщение");
        assertEquals("Личное сообщение", repository.findDescriptions().get(clan));
    }

    @Test
    void doesNotReplaceAnActiveDialog() {
        dialogs.moveTo(USER, context -> Reply.of("Другой диалог"));
        assertTrue(click(button(send("/clan FOX"), EDIT).callbackData()).notice().isPresent());
        assertEquals("Другой диалог", send("Текст").text());
    }
}
