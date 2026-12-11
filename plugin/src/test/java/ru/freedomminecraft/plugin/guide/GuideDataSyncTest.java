package ru.freedomminecraft.plugin.guide;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Queue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicLong;
import java.util.logging.Level;
import java.util.logging.Logger;

import org.junit.jupiter.api.Test;

import ru.freedomminecraft.common.api.guide.ClanSnapshotRequest;
import ru.freedomminecraft.common.api.guide.ClanSnapshotRequest.ClanInfo;
import ru.freedomminecraft.common.api.guide.RaceSnapshotRequest;
import ru.freedomminecraft.common.api.guide.RaceSnapshotRequest.RaceCount;

class GuideDataSyncTest {
    private final TestEnvironment environment = new TestEnvironment();
    private final AtomicLong revisions = new AtomicLong();
    private final GuideDataSync sync = new GuideDataSync(
        environment, testLogger(), revisions::incrementAndGet
    );

    @Test
    void publishesClansInTheBackgroundWhenRaceCollectionFails() {
        environment.failRaces = true;

        sync.sync();

        assertEquals(1, environment.tasks.size());
        assertEquals(0, revisions.get());
        assertTrue(environment.sentClans.isEmpty());

        environment.tasks.remove().run();

        assertEquals(List.of(new ClanSnapshotRequest(1, List.of())), environment.sentClans);
        assertTrue(environment.sentRaces.isEmpty());
    }

    @Test
    void skipsOverlappingCyclesAndResumesAfterARejectedSnapshot() {
        var clanReply = new CompletableFuture<Void>();
        environment.clanReply = clanReply;

        sync.sync();
        sync.sync();
        assertEquals(1, environment.tasks.size());
        environment.tasks.remove().run();

        assertEquals(
            List.of(new RaceSnapshotRequest(1, List.of(new RaceCount("Человек", 4)))),
            environment.sentRaces
        );
        assertEquals(List.of(new ClanSnapshotRequest(1, List.of())), environment.sentClans);

        sync.sync();
        assertTrue(environment.tasks.isEmpty());

        clanReply.completeExceptionally(new IllegalStateException("HTTP 409"));
        environment.clanReply = CompletableFuture.completedFuture(null);

        sync.sync();
        environment.tasks.remove().run();

        assertEquals(List.of(1L, 2L),
            environment.sentRaces.stream().map(RaceSnapshotRequest::revision).toList());
        assertEquals(List.of(1L, 2L),
            environment.sentClans.stream().map(ClanSnapshotRequest::revision).toList());
    }

    @Test
    void sendsNothingAndKeepsRevisionWhenBothSourcesAreUnavailable() {
        environment.races = Optional.empty();
        environment.clans = Optional.empty();

        sync.sync();

        assertTrue(environment.tasks.isEmpty());
        assertTrue(environment.sentRaces.isEmpty());
        assertTrue(environment.sentClans.isEmpty());
        assertEquals(0, revisions.get());
    }

    private static Logger testLogger() {
        Logger logger = Logger.getAnonymousLogger();
        logger.setLevel(Level.OFF);
        return logger;
    }

    private static final class TestEnvironment implements GuideDataSync.Environment {
        private final Queue<Runnable> tasks = new ArrayDeque<>();
        private final List<RaceSnapshotRequest> sentRaces = new ArrayList<>();
        private final List<ClanSnapshotRequest> sentClans = new ArrayList<>();
        private Optional<List<RaceCount>> races = Optional.of(List.of(new RaceCount("Человек", 4)));
        private Optional<List<ClanInfo>> clans = Optional.of(List.of());
        private CompletableFuture<Void> clanReply = CompletableFuture.completedFuture(null);
        private boolean failRaces;

        @Override
        public Optional<List<RaceCount>> collectRaces() {
            if (failRaces) {
                throw new IllegalStateException("Origins-Reborn недоступен");
            }
            return races;
        }

        @Override
        public Optional<List<ClanInfo>> collectClans() {
            return clans;
        }

        @Override
        public void executeAsync(Runnable task) {
            tasks.add(task);
        }

        @Override
        public CompletableFuture<Void> publishRaces(RaceSnapshotRequest snapshot) {
            sentRaces.add(snapshot);
            return CompletableFuture.completedFuture(null);
        }

        @Override
        public CompletableFuture<Void> publishClans(ClanSnapshotRequest snapshot) {
            sentClans.add(snapshot);
            return clanReply;
        }
    }
}
