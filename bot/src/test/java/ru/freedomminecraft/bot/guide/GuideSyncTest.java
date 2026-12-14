package ru.freedomminecraft.bot.guide;

import java.util.List;

import org.junit.jupiter.api.Test;

import ru.freedomminecraft.common.api.guide.RaceSnapshotRequest;
import ru.freedomminecraft.common.api.guide.RaceSnapshotRequest.RaceCount;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GuideSyncTest {
    private final GuideSync guide = new GuideSync(new InMemoryGuideRepository());

    @Test
    void invalidSnapshotDoesNotReplacePreviousData() {
        var race = new RaceCount("Эльф", 3);
        guide.save(new RaceSnapshotRequest(1, List.of(race)));
        assertThrows(IllegalArgumentException.class,
            () -> guide.save(new RaceSnapshotRequest(2, List.of(race, race))));
        assertThrows(IllegalArgumentException.class,
            () -> guide.save(new RaceSnapshotRequest(0, List.of())));
        assertEquals(3, guide.races().load().orElseThrow().races().getFirst().players());
        assertTrue(guide.clans().load().isEmpty());
    }
}
