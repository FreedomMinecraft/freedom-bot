package ru.freedomminecraft.plugin;

import java.net.URI;
import java.time.Duration;
import java.util.Optional;

import org.bukkit.plugin.java.JavaPlugin;

import ru.freedomminecraft.plugin.api.BotApiClient;
import ru.freedomminecraft.plugin.api.PingResult;
import ru.freedomminecraft.plugin.command.BotPingCommand;
import ru.freedomminecraft.plugin.command.Cooldown;
import ru.freedomminecraft.plugin.command.TgLinkCommand;

public final class FreedomPlugin extends JavaPlugin{

    @Override
    public void onEnable() {
        getLogger().info("Плагин включен, версия " + getPluginMeta().getVersion());
        saveDefaultConfig();

        Optional<BotApiClient> client = createClient();
        client.ifPresent(this::checkConnection);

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
        return Optional.of(new BotApiClient(url, key, timeout, getLogger()));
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
