package ru.freedomminecraft.bot.guide;

import java.util.List;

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
}
