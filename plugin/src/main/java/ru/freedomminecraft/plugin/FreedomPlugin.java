package ru.freedomminecraft.plugin;

import java.net.URI;
import java.time.Duration;
import java.util.Optional;

import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

import ru.freedomminecraft.plugin.api.BotApiClient;
import ru.freedomminecraft.plugin.api.PersistentRequestOrder;
import ru.freedomminecraft.plugin.guide.GuideDataSync;
import ru.freedomminecraft.plugin.api.PingResult;
import ru.freedomminecraft.plugin.command.BotPingCommand;
import ru.freedomminecraft.plugin.command.Cooldown;
import ru.freedomminecraft.plugin.command.TgLinkCommand;
import ru.freedomminecraft.plugin.login.LoginCheckService;
import ru.freedomminecraft.plugin.login.LoginListener;

public final class FreedomPlugin extends JavaPlugin{
    private LoginCheckService loginChecks;
    private BukkitTask guideSyncTask;

    @Override
    public void onEnable() {
        getLogger().info("Плагин включен, версия " + getPluginMeta().getVersion());
        saveDefaultConfig();

        Optional<BotApiClient> client = createClient();
        client.ifPresent(this::checkConnection);

        client.ifPresent(apiClient -> {
            loginChecks = new LoginCheckService(this, apiClient);
            getServer().getPluginManager().registerEvents(new LoginListener(loginChecks), this);

            var guideOrder = new PersistentRequestOrder(
                getDataFolder().toPath().resolve("guide-order.txt"), 0
            );
            guideSyncTask = GuideDataSync.start(this, apiClient, guideOrder);
        });

        Cooldown cooldown = new Cooldown(
            Duration.ofSeconds(getConfig().getInt("cooldown-seconds")), System::currentTimeMillis);
        registerCommand("botping", "Проверить связь с Telegram-ботом",
            new BotPingCommand(this, client, cooldown));

        Cooldown linkCooldown = new Cooldown(
            Duration.ofSeconds(getConfig().getInt("cooldown-seconds")), System::currentTimeMillis);
        registerCommand("tglink", "Привязать аккаунт к Telegram", new TgLinkCommand(this, client, linkCooldown));
    }

    @Override
    public void onDisable() {
        if (guideSyncTask != null) {
            guideSyncTask.cancel();
        }

        if (loginChecks != null) {
            loginChecks.clear();
        }
        getLogger().info("Плагин выключен");
    }

    private Optional<BotApiClient> createClient() {
        String key = getConfig().getString("api-key", "");
        if (key.isBlank()) {
            getLogger().warning("api-key не задан в config.yml: связь с ботом выключена.");
            return Optional.empty();
        }
        URI url = URI.create(getConfig().getString("bot-url", ""));
        Duration timeout = Duration.ofSeconds(getConfig().getInt("timeout-seconds"));
        var order = PersistentRequestOrder.forLogin(
            getDataFolder().toPath().resolve("login-order.txt"));
        return Optional.of(new BotApiClient(url, key, timeout, getLogger(), order));
    }

    private void checkConnection(BotApiClient client) {
        getLogger().info("Проверяю связь с ботом...");
        client.ping().thenAccept(result -> {
            if (result == PingResult.OK) {
                getLogger().info("Связь с ботом: " + result.message());
            } else {
                getLogger().warning("Связь с ботом: " + result.message());
            }
        });
    }
}
