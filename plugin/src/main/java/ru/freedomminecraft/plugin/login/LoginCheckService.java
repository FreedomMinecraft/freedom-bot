package ru.freedomminecraft.plugin.login;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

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
        LoginSession session = new LoginSession(ip);
        sessions.put(playerId, session);
        frozenPlayers.add(playerId);

        apiClient.login(playerId, session.ip())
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
                        plugin.getLogger().warning(
                            "Не удалось проверить вход игрока " + playerId + ": " + error
                        );
                        end(playerId);
                        player.kickPlayer("Не удалось проверить вход. Попробуйте позже.");
                        return;
                    }

                    switch (response.result()) {
                        case NOT_LINKED, KNOWN_IP -> end(playerId);
                        case CONFIRM_SENT -> {
                            end(playerId);
                            player.kickPlayer("Ожидание подтверждения входа ещё не подключено.");
                        }
                    }
                });
            });
    }

    void end(UUID playerId) {
        sessions.remove(playerId);
        frozenPlayers.remove(playerId);
    }

    public void clear() {
        sessions.clear();
        frozenPlayers.clear();
    }

    boolean isFrozen(UUID playerId) {
        return frozenPlayers.contains(playerId);
    }

    private record LoginSession(String ip){}
}
