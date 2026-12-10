package ru.freedomminecraft.plugin.login;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Logger;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import ru.freedomminecraft.common.api.login.status.LoginStatus;
import ru.freedomminecraft.plugin.api.BotApiClient.LoginApiException;
import ru.freedomminecraft.plugin.api.BotApiClient;

public final class LoginCheckService {
    private final Environment environment;
    private final BotApiClient apiClient;

    public LoginCheckService(JavaPlugin plugin, BotApiClient apiClient) {
        this(new Environment() {
            @Override
            public void execute(Runnable action) {
                if (plugin.isEnabled()) {
                    Bukkit.getScheduler().runTask(plugin, action);
                }
            }

            @Override
            public Runnable schedule(Runnable action, long ticks) {
                return Bukkit.getScheduler().runTaskLater(plugin, action, ticks)::cancel;
            }

            @Override
            public boolean isOnline(UUID playerId) {
                Player player = Bukkit.getPlayer(playerId);
                return player != null && player.isOnline();
            }

            @Override
            public void message(UUID playerId, String message) {
                Player player = Bukkit.getPlayer(playerId);
                if (player != null && player.isOnline()) {
                    player.sendMessage(message);
                }
            }

            @Override
            public void kick(UUID playerId, String message) {
                Player player = Bukkit.getPlayer(playerId);
                if (player != null && player.isOnline()) {
                    player.kickPlayer(message);
                }
            }

            @Override
            public Logger logger() {
                return plugin.getLogger();
            }
        }, apiClient);
    }

    LoginCheckService(Environment environment, BotApiClient apiClient) {
        this.environment = environment;
        this.apiClient = apiClient;
    }

    interface Environment {
        void execute(Runnable action);
        Runnable schedule(Runnable action, long ticks);
        boolean isOnline(UUID playerId);
        void message(UUID playerId, String message);
        void kick(UUID playerId, String message);
        Logger logger();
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
                environment.execute(() -> {
                    if (sessions.get(playerId) != session) {
                        return;
                    }

                    if (!environment.isOnline(playerId)) {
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

                        environment.logger().warning(
                            "Не удалось проверить вход игрока " + playerId + ": " + cause);
                        reject(playerId, "Не удалось проверить вход. Попробуйте позже.");
                        return;
                    }

                    switch (response.result()) {
                        case NOT_LINKED, KNOWN_IP -> end(playerId);
                        case CONFIRM_SENT -> waitForConfirmation(playerId, session, response.requestId());
                    }
                });
            });
    }

    private void waitForConfirmation(UUID playerId, LoginSession session, String requestId) {
        session.requestId = requestId;
        environment.message(playerId, "Вход с нового IP. Подтвердите его в Telegram.");

        session.expiry = environment.schedule(() -> {
            if (sessions.get(playerId) == session) {
                session.cancelTasks();
                session.deadlineReached = true;
                if (!session.pollInFlight) {
                    pollStatus(playerId, session, true);
                }
            }
        }, 20L * 120);

        schedulePoll(playerId, session);
    }

    private void schedulePoll(UUID playerId, LoginSession session) {
        session.nextPoll = environment.schedule(() -> pollStatus(playerId, session, false), 20L * 3
        );
    }

    private void pollStatus(UUID playerId, LoginSession session, boolean finalCheck) {
        session.nextPoll = null;
        if (sessions.get(playerId) != session || session.pollInFlight) {
            return;
        }

        session.pollInFlight = true;
        apiClient.loginStatus(playerId, session.requestId)
            .whenComplete((response, error) -> environment.execute(() -> {
                if (sessions.get(playerId) != session) {
                    return;
                }
                session.pollInFlight = false;

                if (error != null) {
                    if (finalCheck) {
                        handleFinalPollError(playerId, session, error);
                    } else if (session.deadlineReached && isTemporaryPollError(error)) {
                        session.consecutiveFailures++;
                        pollStatus(playerId, session, true);
                    } else {
                        handlePollError(playerId, session, error);
                    }
                    return;
                }

                session.consecutiveFailures = 0;
                LoginStatus status = response.status();
                if (status == LoginStatus.PENDING && session.deadlineReached) {
                    if (finalCheck) {
                        reject(playerId, "Время подтверждения истекло. Зайдите ещё раз.");
                    } else {
                        pollStatus(playerId, session, true);
                    }
                    return;
                }
                applyStatus(playerId, session, status);
            }));
    }

    private static boolean isTemporaryPollError(Throwable error) {
        return unwrapCompletionError(error) instanceof LoginApiException apiError
            && apiError.isTemporarilyUnavailable();
    }

    private void handleFinalPollError(UUID playerId, LoginSession session, Throwable error) {
        Throwable cause = unwrapCompletionError(error);
        if (cause instanceof LoginApiException apiError
            && apiError.isTemporarilyUnavailable()
            && session.consecutiveFailures >= 2) {
            handleBotUnavailable(playerId);
            return;
        }
        environment.logger().warning(
            "Не удалось получить итоговый статус входа игрока " + playerId + ": " + cause);
        reject(playerId, "Не удалось проверить подтверждение входа. Попробуйте позже.");
    }

    private void handleBotUnavailable(UUID playerId) {
        environment.logger().warning(
            "Бот недоступен при входе игрока " + playerId
                + ". Вход разрешен без подтверждения."
        );
        end(playerId);
    }

    private void reject(UUID playerId, String message) {
        LoginSession session = sessions.remove(playerId);
        if (session != null) {
            session.cancelTasks();
        }
        environment.kick(playerId, message);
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
                environment.logger().warning(
                    "Временный сбой опроса для игрока " + playerId
                        + ". Сбоев подряд: " + session.consecutiveFailures + " из 3."
                );
                schedulePoll(playerId, session);
                return;
            }

            handleBotUnavailable(playerId);
            return;
        }

        environment.logger().warning(
            "Не удалось получить статус входа игрока " + playerId + ": " + cause);
        reject(playerId, "Не удалось проверить подтверждение входа. Попробуйте позже.");
    }

    private void applyStatus(UUID playerId, LoginSession session, LoginStatus status) {
        switch (status) {
            case PENDING -> schedulePoll(playerId, session);
            case CONFIRMED -> {
                end(playerId);
                environment.message(playerId, "Вход подтвержден. Приятной игры!");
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
        private boolean deadlineReached;
        private boolean pollInFlight;
        private Runnable nextPoll;
        private Runnable expiry;

        private LoginSession(String ip) {
            this.ip = ip;
        }

        private void cancelTasks() {
            if (nextPoll != null) {
                nextPoll.run();
            }
            if (expiry != null) {
                expiry.run();
            }
        }
    }
}
