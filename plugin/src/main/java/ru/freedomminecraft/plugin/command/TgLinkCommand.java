package ru.freedomminecraft.plugin.command;

import java.util.Optional;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import io.papermc.paper.command.brigadier.BasicCommand;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import ru.freedomminecraft.common.api.BotApi;
import ru.freedomminecraft.plugin.api.BotApiClient;
import ru.freedomminecraft.plugin.api.LinkReply;

public final class TgLinkCommand implements BasicCommand{
    public static final String PERMISSION = "freedombot.link";

    private final Plugin plugin;
    private final Optional<BotApiClient> client;
    private final Cooldown cooldown;

    public TgLinkCommand(Plugin plugin, Optional<BotApiClient> client, Cooldown cooldown)  {
        this.plugin = plugin;
        this.client = client;
        this.cooldown = cooldown;
    }

    @Override
    public void execute(CommandSourceStack source, String[] args) {
        CommandSender sender = source.getSender();
        if (!(sender instanceof Player player)) {
            sender.sendMessage(Component.text("Эту команду вводит игрок на сервере.", NamedTextColor.RED));
            return;
        }
        if (args.length != 1) {
            player.sendMessage(Component.text(
                "Использование: /tglink <код>. Код выдает Telegram-бот по команде /link.", NamedTextColor.YELLOW));
            return;
        }
        if (client.isEmpty()) {
            player.sendMessage(Component.text(LinkReply.UNAVAILABLE.message(), NamedTextColor.RED));
            return;
        }
        if (!cooldown.tryUse(player.getUniqueId())) {
            long seconds = cooldown.secondsLeft(player.getUniqueId());
            player.sendMessage(Component.text("Подождите еще " + seconds + " с.", NamedTextColor.YELLOW));
            return;
        }
        player.sendMessage(Component.text("Проверяю код...", NamedTextColor.GRAY));
        client.get().link(args[0], player.getUniqueId(), player.getName())
            .thenAccept(reply -> reply(player, reply));
    }

    private void reply(Player player, LinkReply reply) {
        if (!plugin.isEnabled()) {
            return; //сервер выключается - отвечать некому
        }
        NamedTextColor color = reply.isSuccess() ? NamedTextColor.GREEN : NamedTextColor.RED;
        plugin.getServer().getScheduler().runTask(plugin,
            () -> player.sendMessage(Component.text(reply.message(), color)));
    }

    @Override
    public String permission() {
        return PERMISSION;
    }
}
