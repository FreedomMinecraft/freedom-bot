package ru.freedomminecraft.bot.guide.command;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.IntStream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import ru.freedomminecraft.bot.link.account.InMemoryLinkRepository;
import ru.freedomminecraft.bot.ui.callback.CallbackDispatcher;
import ru.freedomminecraft.bot.ui.callback.CallbackResult;
import ru.freedomminecraft.bot.ui.command.CommandDispatcher;
import ru.freedomminecraft.bot.ui.command.CommandParser;
import ru.freedomminecraft.bot.ui.command.CommandRegistry;
import ru.freedomminecraft.bot.ui.dialog.DialogSessions;
import ru.freedomminecraft.bot.guide.command.ClanCommand;
import ru.freedomminecraft.bot.guide.command.ClansCommand;
import ru.freedomminecraft.bot.guide.command.GuideCallbacks;
import ru.freedomminecraft.bot.guide.command.RacesCommand;
import ru.freedomminecraft.bot.ui.format.Emoji;
import ru.freedomminecraft.bot.ui.format.Html;
import ru.freedomminecraft.bot.ui.menu.MainMenu;
import ru.freedomminecraft.bot.ui.reply.InlineButton;
import ru.freedomminecraft.bot.ui.reply.Reply;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static ru.freedomminecraft.bot.guide.command.GuideDataSource.Clan;
import static ru.freedomminecraft.bot.guide.command.GuideDataSource.Race;
import static ru.freedomminecraft.bot.guide.command.GuideDataSource.Snapshot;

class GuideCommandsTest {
    private static final UUID LEADER_ID = new UUID(1, 0);
    private static final UUID CLAN_ID = new UUID(0, 1);
    private final AtomicReference<Optional<Snapshot>> snapshot = new AtomicReference<>();
    private CommandDispatcher commands;
    private CallbackDispatcher callbacks;

    @BeforeEach
    void setUp() {
        snapshot.set(Optional.of(new Snapshot(
            List.of(new Race("Эльфы", 0), new Race("Люди & гномы", 12)),
            List.of(new Clan(CLAN_ID, LEADER_ID, "Северный <ветер>", "Chief&Co",
                List.of("Deputy<1>"), 5, "Строим <базы> & дороги"))
        )));
        CommandRegistry registry = new CommandRegistry();
        RacesCommand races = new RacesCommand(snapshot::get);
        ClansCommand clans = new ClansCommand(snapshot::get);
        ClanCommand clan = new ClanCommand(snapshot::get, new InMemoryLinkRepository());
        registry.register(races);
        registry.register(clans);
        registry.register(clan);
        commands = new CommandDispatcher(new CommandParser(), registry, new DialogSessions());
        callbacks = new CallbackDispatcher();
        callbacks.register(new MainMenu(registry));
        callbacks.register(new GuideCallbacks(races, clans, clan));
    }

    @Test
    void racesAppearInGuideAndUseSameLogicAsSlashCommand() {
        Reply menu = click("menu:section.GUIDE").update().orElseThrow();
        InlineButton races = button(menu, "Расы");
        String text = slash("/races").text();
        assertEquals(text, click(races.callbackData()).update().orElseThrow().text());
        assertEquals(Emoji.TOTEM, races.emoji().orElseThrow());
        assertTrue(text.startsWith(Html.title(Emoji.TOTEM, "РАСЫ FREEDOM")));
        assertTrue(text.contains("Всего рас: <b>2</b>"));
        assertFalse(text.contains("Страница"));
        assertTrue(text.contains("<b>Люди &amp; гномы</b> — 12"));
        assertTrue(text.contains("<b>Эльфы</b> — 0"));
    }

    @Test
    void clansMenuUsesSameLogicAndStableUuidForCardButton() {
        Reply menu = click("menu:section.GUIDE").update().orElseThrow();
        Reply fromMenu = click(button(menu, "Кланы").callbackData()).update().orElseThrow();
        assertEquals(slash("/clans").text(), fromMenu.text());
        InlineButton clan = button(fromMenu, "Северный <ветер>");
        assertEquals("guide:clan.0." + CLAN_ID, clan.callbackData());
        assertTrue(clan.callbackData().getBytes(StandardCharsets.UTF_8).length <= 64);
        assertEquals(slash("/clan СЕВЕРНЫЙ   <ветер>"), click(clan.callbackData()).update().orElseThrow());
    }

    @Test
    void clanNamedBackDoesNotHideNavigation() {
        snapshot.set(Optional.of(new Snapshot(List.of(), List.of(
            new Clan(CLAN_ID, LEADER_ID, "Назад", "Chief", List.of(), 1, "")))));
        Reply list = click("menu:clans").update().orElseThrow();
        var rows = list.keyboard().orElseThrow().rows();

        assertEquals(2, rows.size());
        assertEquals("guide:clan.0." + CLAN_ID, rows.getFirst().getFirst().callbackData());
        InlineButton back = rows.getLast().getFirst();
        assertEquals(new InlineButton(Emoji.BACK, "Назад", "menu:section.GUIDE"), back);
        assertEquals("menu:clans", button(click(back.callbackData()).update().orElseThrow(), "Кланы").callbackData());
    }

    @Test
    void shortenedClanNameFitsButtonIncludingEllipsis() {
        String name = "я".repeat(46) + "🎮abc";
        assertEquals("я".repeat(46) + "🎮…", GuidePages.shorten(name, 48));
    }

    @Test
    void cardIncludesAllFieldsAndEscapesHtml() {
        Reply card = slash("/clan Северный <ветер>");
        assertTrue(card.text().contains("<b>КЛАН — «Северный &lt;ветер&gt;»</b>"));
        assertTrue(card.text().contains("Глава: <b>Chief&amp;Co</b>"));
        assertTrue(card.text().contains("Заместители: <b>Deputy&lt;1&gt;</b>"));
        assertTrue(card.text().contains("Участников: <b>5</b>"));
        assertTrue(card.text().contains("<blockquote>Строим &lt;базы&gt; &amp; дороги</blockquote>"));
        Reply list = click(button(card, "К списку кланов").callbackData()).update().orElseThrow();
        assertEquals(slash("/clans").text(), list.text());
        assertEquals("menu:section.GUIDE", button(list, "Назад").callbackData());
    }

    @Test
    void distinguishesNotSyncedFromEmptySnapshotAndReadsLatestSnapshot() {
        snapshot.set(Optional.empty());
        assertTrue(slash("/races").text().contains("пока не получены"));
        assertTrue(slash("/clans").text().contains("пока не получены"));
        assertTrue(slash("/clan Северный").text().contains("пока не получены"));
        snapshot.set(Optional.of(new Snapshot(List.of(), List.of())));
        assertTrue(slash("/races").text().contains("Список рас пуст."));
        assertTrue(slash("/clans").text().contains("Список кланов пуст."));
    }

    @Test
    void handlesMissingArgumentUnknownClanAndStaleOrMalformedButton() {
        assertTrue(slash("/clan").text().contains("<code>/clan Северный ветер</code>"));
        assertTrue(slash("/clan Такого клана нет").text().contains("Клан не найден"));
        assertTrue(click("guide:clan.not-a-uuid").notice().isPresent());
        assertTrue(click("guide:clans.-1").notice().isPresent());
        assertTrue(click("guide:clan.-1." + CLAN_ID).notice().isPresent());
        assertTrue(click("guide:clan." + new UUID(0, 2)).update().orElseThrow()
            .text().contains("Клан больше недоступен"));
    }

    @Test
    void ambiguousClanNamesStillOpenTheCorrectCardByUuid() {
        List<Clan> clans = new ArrayList<>(snapshot.get().orElseThrow().clans());
        UUID other = new UUID(0, 2);
        clans.add(new Clan(other, LEADER_ID, "северный <ветер>", "OtherChief", List.of(), 1, ""));
        snapshot.set(Optional.of(new Snapshot(List.of(), clans)));
        assertTrue(slash("/clan Северный <ветер>").text().contains("несколько кланов"));
        Reply card = click("guide:clan." + other).update().orElseThrow();
        assertTrue(card.text().contains("Глава: <b>OtherChief</b>"));
        assertTrue(card.text().contains("Заместители: <b>нет</b>"));
        assertTrue(card.text().contains("<i>Глава клана пока не добавил описание.</i>"));
    }

    @Test
    void largeListsHaveNavigationAndLongNamesDontEnterCallbackData() {
        List<Clan> clans = IntStream.rangeClosed(1, 10).mapToObj(i ->
            new Clan(new UUID(0, i), LEADER_ID, "%02d ".formatted(i) + "Очень длинное название ".repeat(20),
                "Chief", List.of(), 1, "")).toList();
        List<Race> races = IntStream.rangeClosed(1, 10)
            .mapToObj(i -> new Race("Раса %02d".formatted(i), i)).toList();
        snapshot.set(Optional.of(new Snapshot(races, clans)));

        Reply first = slash("/clans");
        assertTrue(first.text().contains("Страница 1 из 2"));
        assertTrue(first.text().contains("08 Очень"));
        assertFalse(first.text().contains("09 Очень"));
        Reply second = click(button(first, "Следующая").callbackData()).update().orElseThrow();
        assertTrue(second.text().contains("Страница 2 из 2"));
        assertTrue(second.text().contains("10 Очень"));
        assertEquals("guide:clans.0", button(second, "Предыдущая").callbackData());
        assertEquals("menu:section.GUIDE", button(second, "Назад").callbackData());

        Reply racesSecond = click(button(slash("/races"), "Следующая").callbackData())
            .update().orElseThrow();
        assertTrue(racesSecond.text().contains("<b>Раса 10</b> — 10"));
        assertFalse(racesSecond.text().contains("Раса 08"));
    }

    @Test
    void clanCardReturnsToThePageThatOpenedIt() {
        List<Clan> clans = IntStream.rangeClosed(1, 25).mapToObj(i ->
                new Clan(new UUID(0, i), LEADER_ID, "Клан %02d".formatted(i), "Chief", List.of(), 1, ""))
            .toList();
        snapshot.set(Optional.of(new Snapshot(List.of(), clans)));

        Reply list = slash("/clans");
        for (int i = 0; i < 2; i++) {
            list = click(button(list, "Следующая").callbackData()).update().orElseThrow();
        }
        InlineButton clan = button(list, "Клан 17");
        assertEquals("guide:clan.2." + new UUID(0, 17), clan.callbackData());
        Reply card = click(clan.callbackData()).update().orElseThrow();
        assertTrue(card.text().contains("<b>КЛАН — «Клан 17»</b>"));
        assertEquals(list, click(button(card, "К списку кланов").callbackData()).update().orElseThrow());
        assertEquals("guide:clans.0", button(slash("/clan Клан 17"), "К списку кланов").callbackData());
    }

    @Test
    void racesKeepPageNumbersAndReturnToGuide() {
        var races = IntStream.rangeClosed(1, 17)
            .mapToObj(i -> new Race("Раса %02d".formatted(i), i)).toList();
        snapshot.set(Optional.of(new Snapshot(races, List.of())));

        Reply first = click("menu:races").update().orElseThrow();
        assertTrue(first.text().contains("Страница 1 из 3"));
        assertEquals(Emoji.ARROW_RIGHT, button(first, "Следующая").emoji().orElseThrow());
        assertEquals(1, first.keyboard().orElseThrow().rows().getFirst().size());

        Reply second = click(button(first, "Следующая").callbackData()).update().orElseThrow();
        assertTrue(second.text().contains("Страница 2 из 3"));
        assertEquals(Emoji.ARROW_LEFT, button(second, "Предыдущая").emoji().orElseThrow());
        assertEquals(first, click(button(second, "Предыдущая").callbackData()).update().orElseThrow());

        Reply last = click(button(second, "Следующая").callbackData()).update().orElseThrow();
        assertTrue(last.text().contains("Страница 3 из 3"));
        assertTrue(last.text().contains("<b>Раса 17</b> — 17"));
        assertEquals(1, last.keyboard().orElseThrow().rows().getFirst().size());
        assertEquals(Emoji.BACK, button(last, "Назад").emoji().orElseThrow());
        assertEquals(click("menu:section.GUIDE").update(), click(button(last, "Назад").callbackData()).update());
    }

    @Test
    void outdatedRacePageUsesLatestSnapshot() {
        Reply reply = click("guide:races.99").update().orElseThrow();
        assertEquals(slash("/races").text(), reply.text());
        assertEquals(1, reply.keyboard().orElseThrow().rows().size());
        assertEquals("menu:section.GUIDE", button(reply, "Назад").callbackData());

        snapshot.set(Optional.empty());
        Reply missing = click("guide:races.1").update().orElseThrow();
        assertTrue(missing.text().contains(Emoji.TIMER.html()));
        assertEquals("menu:section.GUIDE", button(missing, "Назад").callbackData());
        assertTrue(click("guide:races.-1").notice().isPresent());
    }

    @Test
    void clanListShowsEscapedNamesAndLeaders() {
        Reply list = slash("/clans");
        assertTrue(list.text().startsWith(Html.title(Emoji.FLAG, "КЛАНЫ FREEDOM")));
        assertTrue(list.text().contains("Всего кланов: <b>1</b>"));
        assertTrue(list.text().contains("<b>Северный &lt;ветер&gt;</b> — Chief&amp;Co"));
        assertTrue(list.text().contains("<code>/clan &lt;название&gt;</code>"));
        assertFalse(list.text().contains("Страница"));
        assertEquals(Emoji.FLAG, button(list, "Северный <ветер>").emoji().orElseThrow());
    }

    @Test
    void missingClanKeepsReturnPageAfterListShrinks() {
        Reply missing = click("guide:clan.2." + new UUID(0, 99)).update().orElseThrow();
        InlineButton back = button(missing, "К списку кланов");
        assertEquals(Emoji.BACK, back.emoji().orElseThrow());
        assertEquals("guide:clans.2", back.callbackData());
        assertEquals(slash("/clans").text(), click(back.callbackData()).update().orElseThrow().text());
    }

    @Test
    void clanDescriptionCannotCloseQuoteOrInsertHtml() {
        Clan clan = new Clan(CLAN_ID, LEADER_ID, "A&B", "Alex", List.of("Sam", "Steve"), 3,
            "Строка 1\n</blockquote><b>текст</b>");
        snapshot.set(Optional.of(new Snapshot(List.of(), List.of(clan))));
        String text = slash("/clan A&B").text();
        assertTrue(text.contains("Заместители: <b>Sam, Steve</b>"));
        assertTrue(text.contains("<blockquote>Строка 1\n&lt;/blockquote&gt;&lt;b&gt;текст&lt;/b&gt;</blockquote>"));
    }

    private Reply slash(String text) {
        return commands.dispatch(1L, 2L, text).orElseThrow();
    }

    private CallbackResult click(String callbackData) {
        return callbacks.dispatch(1L, 2L, 3, callbackData);
    }

    private static InlineButton button(Reply reply, String label) {
        return reply.keyboard().orElseThrow().rows().stream().flatMap(List::stream)
            .filter(button -> button.text().equals(label)).findFirst().orElseThrow();
    }
}
