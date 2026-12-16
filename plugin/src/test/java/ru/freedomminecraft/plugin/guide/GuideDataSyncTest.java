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
    void keepsPublishingRacesWhileClanRequestIsPending() {
        var clanReply = new CompletableFuture<Void>();
        environment.clanReply = clanReply;

        sync.sync();
        sync.sync();
        runScheduledTasks();

        assertEquals(1, environment.sentRaces.size());
        assertEquals(1, environment.sentClans.size());

        environment.races = Optional.of(List.of(new RaceCount("Человек", 5)));
        sync.sync();
        runScheduledTasks();

        assertEquals(2, environment.sentRaces.size());
        assertEquals(List.of(new RaceCount("Человек", 5)), environment.sentRaces.get(1).races());
        assertTrue(environment.sentRaces.get(1).revision() > environment.sentRaces.get(0).revision());
        assertEquals(1, environment.sentClans.size());

        clanReply.completeExceptionally(new IllegalStateException("HTTP 409"));
        environment.clanReply = CompletableFuture.completedFuture(null);

        sync.sync();
        runScheduledTasks();

        assertEquals(2, environment.sentClans.size());
        assertTrue(environment.sentClans.get(1).revision() > environment.sentClans.get(0).revision());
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

    @Test
    void retriesOnlyTimedOutClansAndSkipsUnchangedData() {
        environment.clanReply = CompletableFuture.failedFuture(
            new java.util.concurrent.TimeoutException()
        );

        sync.sync();

        environment.tasks.remove().run();
        environment.tasks.remove().run();

        environment.clanReply = CompletableFuture.completedFuture(null);
        runScheduledTasks();

        sync.sync();
        runScheduledTasks();

        assertEquals(1, environment.sentRaces.size());
        assertEquals(2, environment.sentClans.size());

        sync.sync(true);
        runScheduledTasks();

        assertEquals(2, environment.sentRaces.size());
        assertEquals(3, environment.sentClans.size());
    }

    private static Logger testLogger() {
        Logger logger = Logger.getAnonymousLogger();
        logger.setLevel(Level.OFF);
        return logger;
    }

    private void runScheduledTasks() {
        while (!environment.tasks.isEmpty()) {
            environment.tasks.remove().run();
        }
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
