package ru.freedomminecraft.plugin.login;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import java.util.concurrent.CompletionException;
import org.bukkit.scheduler.BukkitTask;

import ru.freedomminecraft.common.api.login.status.LoginStatus;
import ru.freedomminecraft.plugin.api.BotApiClient.LoginApiException;
import ru.freedomminecraft.plugin.api.BotApiClient;

public final class LoginCheckService {
    private final JavaPlugin plugin;
    private final BotApiClient apiClient;

    public LoginCheckService(JavaPlugin plugin, BotApiClient apiClient) {
        this.plugin = plugin;
        this.apiClient = apiClient;
    }

    /** Сессии создаются и удаляются на главном потоке Paper */
    private final Map<UUID, LoginSession> sessions = new HashMap<>();

    /** Обработчик чата может читать это множество из другого потока */
    private final Set<UUID> frozenPlayers = ConcurrentHashMap.newKeySet();

    void begin(UUID playerId, String ip) {
        end(playerId);
        LoginSession session = new LoginSession(ip);
        sessions.put(playerId, session);
        frozenPlayers.add(playerId);

        apiClient.login(playerId, session.ip)
            .whenComplete((response, error) -> {
                if (!plugin.isEnabled()) {
                    return;
                }

                Bukkit.getScheduler().runTask(plugin, () -> {
                    if (sessions.get(playerId) != session) {
                        return;
                    }

                    Player player = Bukkit.getPlayer(playerId);
                    if (player == null || !player.isOnline()) {
                        end(playerId);
                        return;
                    }

                    if (error != null) {
                        Throwable cause = unwrapCompletionError(error);
                        if (cause instanceof LoginApiException apiError
                            && apiError.isTemporarilyUnavailable()) {
                            handleBotUnavailable(playerId);
                            return;
                        }

                        plugin.getLogger().warning(
                            "Не удалось проверить вход игрока " + playerId + ": " + cause);
                        reject(playerId, "Не удалось проверить код. Попробуйте позже.");
                        return;
                    }

                    switch (response.result()) {
                        case NOT_LINKED, KNOWN_IP -> end(playerId);
                        case CONFIRM_SENT -> waitForConfirmation(player, session, response.requestId());
                    }
                });
            });
    }

    private void waitForConfirmation(Player player, LoginSession session, String requestId) {
        UUID playerId = player.getUniqueId();
        session.requestId = requestId;
        player.sendMessage("Вход с нового IP. Подтвердите его в Telegram.");

        session.expiry = Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (sessions.get(playerId) == session) {
                reject(playerId, "Время подтверждения истекло. Зайдите ещё раз.");
            }
            }, 20L * 120);

        schedulePoll(playerId, session);
    }

    private void schedulePoll(UUID playerId, LoginSession session) {
        session.nextPoll = Bukkit.getScheduler().runTaskLater(
            plugin, () -> pollStatus(playerId, session), 20L * 3
        );
    }

    private void pollStatus(UUID playerId, LoginSession session) {
        session.nextPoll = null;
        if (sessions.get(playerId) != session) {
            return;
        }

        apiClient.loginStatus(playerId, session.requestId)
            .whenComplete((response, error) -> {
                if (!plugin.isEnabled()) {
                    return;
                }

                Bukkit.getScheduler().runTask(plugin, () -> {
                    if (sessions.get(playerId) != session) {
                        return;
                    }

                    if (error != null) {
                        handlePollError(playerId, session, error);
                        return;
                    }

                    session.consecutiveFailures = 0;
                    applyStatus(playerId, session, response.status());
                });
            });
    }

    private void handleBotUnavailable(UUID playerId) {
        if (plugin.getServer().getPluginManager().isPluginEnabled("LiteBans")) {
            plugin.getLogger().warning(
                "Бот недоступен при входе игрока " + playerId
                    + ". Проверка истории LiteBans еще не подключена."
            );
            reject(playerId, "Бот подтверждения недоступен. Попробуйте позже.");
            return;
        }

        plugin.getLogger().warning(
            "Бот недоступен при входе игрока " + playerId
            + ". LiteBans не активен, вход разрешен."
        );
        end(playerId);
    }

    private void reject(UUID playerId, String message) {
        end(playerId);
        Player player = Bukkit.getPlayer(playerId);
        if (player != null && player.isOnline()) {
            player.kickPlayer(message);
        }
    }

    private static Throwable unwrapCompletionError(Throwable error) {
        Throwable cause = error;
        while (cause instanceof CompletionException && cause.getCause() != null) {
            cause = cause.getCause();
        }
        return cause;
    }

    private void handlePollError(UUID playerId, LoginSession session, Throwable error) {
        Throwable cause = unwrapCompletionError(error);

        if (cause instanceof LoginApiException apiError
            && apiError.isTemporarilyUnavailable()) {
            session.consecutiveFailures++;

            if (session.consecutiveFailures < 3) {
                plugin.getLogger().warning(
                    "Временный сбой опроса для игрока " + playerId
                    + ". Сбоев подряд: " + session.consecutiveFailures + " из 3."
                );
                schedulePoll(playerId, session);
                return;
            }

            handleBotUnavailable(playerId);
            return;
        }

        plugin.getLogger().warning(
            "Не удалось получить статус входа игрока " + playerId + ": " + cause);
        reject(playerId, "Не удалось проверить подтверждение входа. Попробуйте позже.");
    }

    private void applyStatus(UUID playerId, LoginSession session, LoginStatus status) {
        switch (status) {
            case PENDING -> schedulePoll(playerId, session);
            case CONFIRMED -> {
                end(playerId);
                Player player = Bukkit.getPlayer(playerId);
                if (player != null && player.isOnline()) {
                    player.sendMessage("Вход подтвержден. Приятной игры!");
                }
            }
            case DENIED -> reject(playerId, "Вход отклонен владельцем аккаунта.");
            case EXPIRED -> reject(playerId, "Запрос подтверждения устарел. Зайдите еще раз.");
        }
    }

    void end(UUID playerId) {
        LoginSession session = sessions.remove(playerId);
        if (session != null) {
            session.cancelTasks();
        }
        frozenPlayers.remove(playerId);
    }

    public void clear() {
        for (LoginSession session : sessions.values()) {
            session.cancelTasks();
        }
        sessions.clear();
        frozenPlayers.clear();
    }

    boolean isFrozen(UUID playerId) {
        return frozenPlayers.contains(playerId);
    }

    private static final class LoginSession {
        private final String ip;
        private String requestId;
        private int consecutiveFailures;
        private BukkitTask nextPoll;
        private BukkitTask expiry;

        private LoginSession(String ip) {
            this.ip = ip;
        }

        private void cancelTasks() {
            if (nextPoll != null) {
                nextPoll.cancel();
            }
            if (expiry != null) {
                expiry.cancel();
            }
        }
    }
}
