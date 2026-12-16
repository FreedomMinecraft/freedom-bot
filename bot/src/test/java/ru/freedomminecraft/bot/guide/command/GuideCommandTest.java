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
    private static final UUID CLAN_ID = new UUID(0, 1);
    private final AtomicReference<Optional<Snapshot>> snapshot = new AtomicReference<>();
    private CommandDispatcher commands;
    private CallbackDispatcher callbacks;

    @BeforeEach
    void setUp() {
        snapshot.set(Optional.of(new Snapshot(
            List.of(new Race("Эльфы", 0), new Race("Люди & гномы", 12)),
            List.of(new Clan(CLAN_ID, "Северный <ветер>", "Chief&Co",
                List.of("Deputy<1>"), 5, "Строим <базы> & дороги"))
        )));
        CommandRegistry registry = new CommandRegistry();
        RacesCommand races = new RacesCommand(snapshot::get);
        ClansCommand clans = new ClansCommand(snapshot::get);
        ClanCommand clan = new ClanCommand(snapshot::get);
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
        assertTrue(text.contains("Люди &amp; гномы — 12"));
        assertTrue(text.contains("Эльфы — 0"));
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
    void cardIncludesAllFieldsAndEscapesHtml() {
        Reply card = slash("/clan Северный <ветер>");
        assertTrue(card.text().contains("<b>Северный &lt;ветер&gt;</b>"));
        assertTrue(card.text().contains("Глава: Chief&amp;Co"));
        assertTrue(card.text().contains("Заместители: Deputy&lt;1&gt;"));
        assertTrue(card.text().contains("Участников: 5"));
        assertTrue(card.text().contains("Описание: Строим &lt;базы&gt; &amp; дороги"));
        Reply list = click(button(card, "⬅️ К списку").callbackData()).update().orElseThrow();
        assertEquals(slash("/clans").text(), list.text());
        assertEquals("menu:section.GUIDE", button(list, "⬅️ Назад").callbackData());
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
        assertTrue(slash("/clan").text().contains("Использование"));
        assertTrue(slash("/clan Такого клана нет").text().contains("Клан не найден"));
        assertTrue(click("guide:clan.not-a-uuid").notice().isPresent());
        assertTrue(click("guide:clans.-1").notice().isPresent());
        assertTrue(click("guide:clan.-1." + CLAN_ID).notice().isPresent());
        assertTrue(click("guide:clan." + new UUID(0, 2)).update().orElseThrow()
            .text().contains("Клан больше не доступен"));
    }

    @Test
    void ambiguousClanNamesStillOpenTheCorrectCardByUuid() {
        List<Clan> clans = new ArrayList<>(snapshot.get().orElseThrow().clans());
        UUID other = new UUID(0, 2);
        clans.add(new Clan(other, "северный <ветер>", "OtherChief", List.of(), 1, ""));
        snapshot.set(Optional.of(new Snapshot(List.of(), clans)));
        assertTrue(slash("/clan Северный <ветер>").text().contains("несколько кланов"));
        Reply card = click("guide:clan." + other).update().orElseThrow();
        assertTrue(card.text().contains("Глава: OtherChief"));
        assertTrue(card.text().contains("Заместители: нет"));
        assertTrue(card.text().contains("Описание: Пока нет."));
    }

    @Test
    void largeListsHaveNavigationAndLongNamesDontEnterCallbackData() {
        List<Clan> clans = IntStream.rangeClosed(1, 10).mapToObj(i ->
            new Clan(new UUID(0, i), "%02d ".formatted(i) + "Очень длинное название ".repeat(20),
                "Chief", List.of(), 1, "")).toList();
        List<Race> races = IntStream.rangeClosed(1, 10)
            .mapToObj(i -> new Race("Раса %02d".formatted(i), i)).toList();
        snapshot.set(Optional.of(new Snapshot(races, clans)));

        Reply first = slash("/clans");
        assertTrue(first.text().contains("08 Очень"));
        assertFalse(first.text().contains("09 Очень"));
        Reply second = click(button(first, "Следующая ▶️").callbackData()).update().orElseThrow();
        assertTrue(second.text().contains("10 Очень"));
        assertEquals("guide:clans.0", button(second, "◀️ Предыдущая").callbackData());
        assertEquals("menu:section.GUIDE", button(second, "⬅️ Назад").callbackData());

        Reply racesSecond = click(button(slash("/races"), "Следующая ▶️").callbackData())
            .update().orElseThrow();
        assertTrue(racesSecond.text().contains("Раса 10 — 10"));
        assertFalse(racesSecond.text().contains("Раса 08"));
    }

    @Test
    void clanCardReturnsToThePageThatOpenedIt() {
        List<Clan> clans = IntStream.rangeClosed(1, 25).mapToObj(i ->
                new Clan(new UUID(0, i), "Клан %02d".formatted(i), "Chief", List.of(), 1, ""))
            .toList();
        snapshot.set(Optional.of(new Snapshot(List.of(), clans)));

        Reply list = slash("/clans");
        for (int i = 0; i < 2; i++) {
            list = click(button(list, "Следующая ▶️").callbackData()).update().orElseThrow();
        }
        InlineButton clan = button(list, "Клан 17");
        assertEquals("guide:clan.2." + new UUID(0, 17), clan.callbackData());
        Reply card = click(clan.callbackData()).update().orElseThrow();
        assertTrue(card.text().contains("<b>Клан 17</b>"));
        assertEquals(list, click(button(card, "⬅️ К списку").callbackData()).update().orElseThrow());
        assertEquals("guide:clans.0", button(slash("/clan Клан 17"), "⬅️ К списку").callbackData());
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
