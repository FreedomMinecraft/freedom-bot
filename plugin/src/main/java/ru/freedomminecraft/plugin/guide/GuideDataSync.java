package ru.freedomminecraft.plugin.guide;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.function.LongSupplier;
import java.util.function.Supplier;
import java.util.logging.Level;
import java.util.logging.Logger;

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
    private CompletableFuture<Void> pending = CompletableFuture.completedFuture(null);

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
        if (!pending.isDone()) {
            return;
        }

        Optional<List<RaceCount>> races = collect("рас", environment::collectRaces);
        Optional<List<ClanInfo>> clans = collect("кланов", environment::collectClans);
        if (races.isEmpty() && clans.isEmpty()) {
            return;
        }

        pending = CompletableFuture.completedFuture(null)
            .thenComposeAsync(ignored -> publish(races, clans), environment::executeAsync)
            .exceptionally(error -> {
                log.log(Level.WARNING, "Не удалось обновить путеводитель", error);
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
