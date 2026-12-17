package ru.freedomminecraft.bot.guide;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import ru.freedomminecraft.bot.ui.command.CommandContext;
import ru.freedomminecraft.bot.guide.command.ClanDescriptionCommand;
import ru.freedomminecraft.bot.guide.command.ClanCommand;
import ru.freedomminecraft.bot.ui.dialog.DialogSessions;
import ru.freedomminecraft.bot.link.account.AccountLink;
import ru.freedomminecraft.bot.link.account.InMemoryLinkRepository;
import ru.freedomminecraft.common.api.guide.ClanSnapshotRequest.ClanInfo;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import ru.freedomminecraft.common.api.guide.ClanSnapshotRequest;
import ru.freedomminecraft.common.api.guide.RaceSnapshotRequest;
import ru.freedomminecraft.common.api.guide.RaceSnapshotRequest.RaceCount;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

public abstract class GuideRepositoryContractTest {
    private GuideRepository repository;

    protected abstract GuideRepository createRepository() throws Exception;

    @BeforeEach
    void setUp() throws Exception {
        repository = createRepository();
    }

    @Test
    void listsArriveIndependently() {
        assertTrue(repository.findRaces().isEmpty());
        assertTrue(repository.findClans().isEmpty());
        var races = new RaceSnapshotRequest(10, List.of(new RaceCount("Эльф", 0)));
        repository.saveRaces(races);
        assertTrue(repository.findClans().isEmpty());
        var clans = new ClanSnapshotRequest(2, List.of());
        repository.saveClans(clans);
        assertEquals(races, repository.findRaces().orElseThrow());
        assertEquals(clans, repository.findClans().orElseThrow());
    }

    @Test
    void onlyNewerRevisionReplacesList() {
        var races = new RaceSnapshotRequest(7, List.of(new RaceCount("Эльф", 3)));
        repository.saveRaces(races);
        repository.saveRaces(new RaceSnapshotRequest(7, List.of()));
        repository.saveRaces(new RaceSnapshotRequest(6, List.of()));
        assertEquals(races, repository.findRaces().orElseThrow());
        repository.saveRaces(new RaceSnapshotRequest(8, List.of()));
        assertTrue(repository.findRaces().orElseThrow().races().isEmpty());
    }

    private final UUID clan = UUID.randomUUID();
    private final UUID leader = UUID.randomUUID();
    private final InMemoryLinkRepository links = new InMemoryLinkRepository();

    private void publish(long revision, UUID owner) {
        var info = new ClanInfo(clan.toString(), "FOX", owner.toString(), "Alex", List.of(), 3);
        new GuideSync(repository).save(new ClanSnapshotRequest(revision, List.of(info)));
    }

    private String edit(String text) {
        var cards = new ClanCommand(new GuideSync(repository).clans(), links);
        return new ClanDescriptionCommand(links, repository, new DialogSessions(), cards)
            .execute(new CommandContext(123, 42, text)).text();
    }

    @Test
    void leaderCanReplaceDescription() {
        publish(1, leader);
        links.save(new AccountLink(42, leader, "NewNick", Instant.EPOCH));
        edit("Первое");
        edit("  Рысь & Лис  ");
        publish(2, leader);
        var card = new GuideSync(repository).clans().load().orElseThrow().clans().getFirst();
        assertEquals("Рысь & Лис", card.description());
    }

    @Test
    void sameNickDoesNotGrantAccess() {
        publish(1, leader);
        links.save(new AccountLink(42, UUID.randomUUID(), "Alex", Instant.EPOCH));
        assertTrue(edit("Подмена").contains("только глава"));
        assertTrue(repository.findDescriptions().isEmpty());
    }

    @Test
    void unlinkedUserCannotEdit() {
        publish(1, leader);
        assertTrue(edit("Подмена").contains("/link"));
        assertTrue(repository.findDescriptions().isEmpty());
    }

    @Test
    void formerLeaderCannotOverwrite() {
        publish(1, leader);
        links.save(new AccountLink(42, leader, "Alex", Instant.EPOCH));
        edit("Исходное");
        publish(2, UUID.randomUUID());
        edit("Подмена");
        assertEquals("Исходное", repository.findDescriptions().get(clan));
    }

    @Test
    void promptAndInvalidInputDoNotWrite() {
        links.save(new AccountLink(42, leader, "Alex", Instant.EPOCH));
        assertTrue(edit("Текст").contains("не загружены"));
        publish(1, leader);
        assertTrue(edit("").contains("/clandesc"));
        edit("а".repeat(1001));
        assertTrue(repository.findDescriptions().isEmpty());
    }

    @Test
    void unlinkRevokesAccess() {
        publish(1, leader);
        links.save(new AccountLink(42, leader, "Alex", Instant.EPOCH));
        edit("До отвязки");
        links.unlink(42);
        assertTrue(edit("После отвязки").contains("/link"));
        assertEquals("До отвязки", repository.findDescriptions().get(clan));
    }
}
