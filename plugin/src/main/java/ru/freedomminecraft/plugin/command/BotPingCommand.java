package ru.freedomminecraft.plugin.command;

import java.util.Optional;

import io.papermc.paper.command.brigadier.BasicCommand;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import ru.freedomminecraft.plugin.api.BotApiClient;
import ru.freedomminecraft.plugin.api.PingResult;

public final class BotPingCommand implements BasicCommand{

    public static final String PERMISSION = "freedombot.ping";

    private final Plugin plugin;
    private final Optional<BotApiClient> client;
    private final Cooldown cooldown;

    public BotPingCommand(Plugin plugin, Optional<BotApiClient> client, Cooldown cooldown) {
        this.plugin = plugin;
        this.client = client;
        this.cooldown = cooldown;
    }

    @Override
    public void execute(CommandSourceStack source, String[] args) {
        CommandSender sender = source.getSender();
        if (client.isEmpty()) {
            sender.sendMessage(Component.text(
                "Связь с ботом не настроена: заполните api-key в config.yml.", NamedTextColor.RED));
            return;
        }
        if (sender instanceof Player player && !cooldown.tryUse(player.getUniqueId())) {
            long seconds = cooldown.secondsLeft(player.getUniqueId());
            sender.sendMessage(Component.text("Подождите ещё " + seconds + " с.", NamedTextColor.YELLOW));
            return;
        }
        sender.sendMessage(Component.text("Проверяю связь с ботом...", NamedTextColor.GRAY));
        client.get().ping().thenAccept(result -> reply(sender,result));
    }

    private void reply(CommandSender sender, PingResult result) {
        if (!plugin.isEnabled()) {
            return; // сервер выключается - отвечать некому
        }
        NamedTextColor color = result == PingResult.OK ? NamedTextColor.GREEN : NamedTextColor.RED;
        plugin.getServer().getScheduler().runTask(plugin,
            () -> sender.sendMessage(Component.text(result.message(), color)));
    }

    @Override
    public String permission() {
        return PERMISSION;
    }
}
