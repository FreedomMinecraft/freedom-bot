package ru.freedomminecraft.plugin.guide;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.function.LongSupplier;
import java.util.function.Supplier;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.function.Function;

import me.ulrich.clans.Clans;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

import ru.freedomminecraft.common.api.guide.ClanSnapshotRequest;
import ru.freedomminecraft.common.api.guide.ClanSnapshotRequest.ClanInfo;
import ru.freedomminecraft.common.api.guide.RaceSnapshotRequest;
import ru.freedomminecraft.common.api.guide.RaceSnapshotRequest.RaceCount;
import ru.freedomminecraft.plugin.api.BotApiClient;

public final class GuideDataSync {
    private static final long FIRST_SYNC_TICKS = 20;
    private static final long SYNC_PERIOD_TICKS = 60 * 20L;

    private final Environment environment;
    private final Logger log;
    private final LongSupplier nextRevision;
    private CompletableFuture<Void> pendingRaces = CompletableFuture.completedFuture(null);
    private CompletableFuture<Void> pendingClans = CompletableFuture.completedFuture(null);

    GuideDataSync(Environment environment, Logger log, LongSupplier nextRevision) {
        this.environment = environment;
        this.log = log;
        this.nextRevision = nextRevision;
    }

    public static BukkitTask start(JavaPlugin plugin, BotApiClient client, LongSupplier nextRevision) {
        var scheduler = plugin.getServer().getScheduler();
        var plugins = plugin.getServer().getPluginManager();

        var sync = new GuideDataSync(new Environment() {
            @Override
            public Optional<List<RaceCount>> collectRaces() {
                if (!plugins.isPluginEnabled("Origins-Reborn")) {
                    return Optional.empty();
                }
                return Optional.of(new OriginsRaceCollector().collect());
            }

            @Override
            public Optional<List<ClanInfo>> collectClans() {
                Plugin provider = plugins.getPlugin("UltimateClans");
                if (provider == null || !provider.isEnabled()) {
                    return Optional.empty();
                }
                return Optional.of(new UltimateClanCollector().collect((Clans) provider));
            }

            @Override
            public void executeAsync(Runnable task) {
                scheduler.runTaskAsynchronously(plugin, task);
            }

            @Override
            public CompletableFuture<Void> publishRaces(RaceSnapshotRequest snapshot) {
                return client.publishRaces(snapshot);
            }

            @Override
            public CompletableFuture<Void> publishClans(ClanSnapshotRequest snapshot) {
                return client.publishClans(snapshot);
            }
        }, plugin.getLogger(), nextRevision);

        return scheduler.runTaskTimer(plugin, sync::sync, FIRST_SYNC_TICKS, SYNC_PERIOD_TICKS);
    }

    void sync() {
        pendingRaces = syncSnapshot(
            pendingRaces,
            "рас",
            environment::collectRaces,
            items -> environment.publishRaces(new RaceSnapshotRequest(nextRevision.getAsLong(), items))
        );
        pendingClans = syncSnapshot(
            pendingClans,
            "кланов",
            environment::collectClans,
            items -> environment.publishClans(new ClanSnapshotRequest(nextRevision.getAsLong(), items))
        );
    }

    private <T> CompletableFuture<Void> syncSnapshot(
        CompletableFuture<Void> pending,
        String data,
        Supplier<Optional<List<T>>> collector,
        Function<List<T>, CompletableFuture<Void>> publish
    ) {
        if (!pending.isDone()) {
            return pending;
        }

        Optional<List<T>> items = collect(data, collector);
        if (items.isEmpty()) {
            return pending;
        }

        return CompletableFuture.completedFuture(items.get())
            .thenComposeAsync(publish, environment::executeAsync)
            .exceptionally(error -> {
                log.log(Level.WARNING, "Не удалось отправить снимок " + data, error);
                return null;
            });
    }

    private <T> Optional<List<T>> collect(String data, Supplier<Optional<List<T>>> collector) {
        try {
            return collector.get();
        } catch (RuntimeException | LinkageError error) {
            log.log(Level.WARNING, "Не удалось собрать список " + data, error);
            return Optional.empty();
        }
    }

    private CompletableFuture<Void> publish(
        Optional<List<RaceCount>> races, Optional<List<ClanInfo>> clans
    ) {
        long revision = nextRevision.getAsLong();

        return CompletableFuture.allOf(
            races.map(items -> environment.publishRaces(new RaceSnapshotRequest(revision, items)))
                .orElseGet(() -> CompletableFuture.completedFuture(null)),
            clans.map(items -> environment.publishClans(new ClanSnapshotRequest(revision, items)))
                .orElseGet(() -> CompletableFuture.completedFuture(null))
        );
    }

    interface Environment {
        Optional<List<RaceCount>> collectRaces();
        Optional<List<ClanInfo>> collectClans();
        void executeAsync(Runnable task);
        CompletableFuture<Void> publishRaces(RaceSnapshotRequest snapshot);
        CompletableFuture<Void> publishClans(ClanSnapshotRequest snapshot);
    }
}
