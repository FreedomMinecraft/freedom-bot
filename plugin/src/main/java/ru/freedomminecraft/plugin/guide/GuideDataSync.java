package ru.freedomminecraft.plugin.guide;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.function.LongSupplier;
import java.util.function.Supplier;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.function.Function;
import java.net.http.HttpTimeoutException;
import java.util.concurrent.CompletionException;
import java.util.concurrent.Executor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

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
    private final State pendingRaces = new State();
    private final State pendingClans = new State();
    private Executor retryExecutor;

    private static final class State {
        CompletableFuture<Void> pending =
            CompletableFuture.completedFuture(null);

        List<?> sent;
        long sentAt;
    }
    GuideDataSync(Environment environment, Logger log, LongSupplier nextRevision) {
        this.environment = environment;
        this.log = log;
        this.nextRevision = nextRevision;
        this.retryExecutor = environment::executeAsync;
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

        sync.retryExecutor = task ->
            scheduler.runTaskLaterAsynchronously(plugin, task, 200L);

        plugin.registerCommand("botsync", "Обновить расы и кланы",
            (source, args) -> {
                var sender = source.getSender();

                if (!sender.hasPermission("freedombot.ping")) {
                    sender.sendMessage("Нет прав.");
                    return;
                }

                sync.sync(true);
                sender.sendMessage("Синхронизация запрошена.");
            });

        return scheduler.runTaskTimer(
            plugin,
            () -> sync.sync(),
            FIRST_SYNC_TICKS,
            SYNC_PERIOD_TICKS
        );
    }

    void sync() {
        sync(false);
    }

    void sync(boolean force) {
        syncSnapshot(
            pendingRaces,
            "рас",
            environment::collectRaces,
            items -> environment.publishRaces(
                new RaceSnapshotRequest(nextRevision.getAsLong(), items)
            ),
            force
        );

        syncSnapshot(
            pendingClans,
            "кланов",
            environment::collectClans,
            items -> environment.publishClans(
                new ClanSnapshotRequest(nextRevision.getAsLong(), items)
            ),
            force
        );
    }

    private <T> void syncSnapshot(
        State state,
        String data,
        Supplier<Optional<List<T>>> collector,
        Function<List<T>, CompletableFuture<Void>> publish,
        boolean force
    ) {
        // Предыдущая отправка ещё не завершена.
        if (!state.pending.isDone()) {
            return;
        }

        var items = collect(data, collector);

        if (items.isEmpty()) {
            return;
        }

        var snapshot = List.copyOf(items.get());

        // Пропускаем неизменившиеся данные в течение 10 минут.
        if (!force && snapshot.equals(state.sent)
            && System.nanoTime() - state.sentAt
            < TimeUnit.MINUTES.toNanos(10)) {
            return;
        }

        state.sent = null;

        state.pending = CompletableFuture.completedFuture(snapshot)
            .thenComposeAsync(publish, environment::executeAsync)
            .exceptionallyCompose(error -> {
                if (!isTimeout(error)) {
                    return CompletableFuture.failedFuture(error);
                }

                log.warning("Тайм-аут отправки " + data
                    + ". Повтор через 10 секунд.");

                return CompletableFuture.completedFuture(snapshot)
                    .thenComposeAsync(publish, retryExecutor);
            })
            .thenRun(() -> {
                // Запоминаем только успешно отправленные данные.
                state.sent = snapshot;
                state.sentAt = System.nanoTime();
            })
            .exceptionally(error -> {
                if (isTimeout(error)) {
                    log.warning("Повторный тайм-аут отправки " + data);
                } else {
                    log.log(Level.WARNING,
                        "Не удалось отправить снимок " + data, error);
                }

                return null;
            });
    }

    private static boolean isTimeout(Throwable error) {
        while (error instanceof CompletionException
            && error.getCause() != null) {
            error = error.getCause();
        }

        return error instanceof TimeoutException
            || error instanceof HttpTimeoutException;
    }

    private <T> Optional<List<T>> collect(String data, Supplier<Optional<List<T>>> collector) {
        try {
            return collector.get();
        } catch (RuntimeException | LinkageError error) {
            log.log(Level.WARNING, "Не удалось собрать список " + data, error);
            return Optional.empty();
        }
    }

    interface Environment {
        Optional<List<RaceCount>> collectRaces();
        Optional<List<ClanInfo>> collectClans();
        void executeAsync(Runnable task);
        CompletableFuture<Void> publishRaces(RaceSnapshotRequest snapshot);
        CompletableFuture<Void> publishClans(ClanSnapshotRequest snapshot);
    }
}
