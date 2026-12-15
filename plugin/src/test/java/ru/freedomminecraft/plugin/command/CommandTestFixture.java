package ru.freedomminecraft.plugin.command;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

import java.time.Duration;
import java.util.UUID;

import org.bukkit.Server;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitScheduler;
import org.junit.jupiter.api.BeforeEach;

import io.papermc.paper.command.brigadier.CommandSourceStack;

import ru.freedomminecraft.plugin.api.BotApiClient;

/**
 * Общее тестовое окружение для команд Minecraft-плагина.
 */
abstract class CommandTestFixture {

    protected static final UUID PLAYER_ID = UUID.randomUUID();
    protected static final String PLAYER_NAME = "Steve";

    protected Plugin plugin;
    protected BotApiClient client;
    protected Player player;
    protected CommandSourceStack source;
    protected BukkitScheduler scheduler;
    protected Cooldown cooldown;

    @BeforeEach
    final void setUpEnvironment() {
        plugin = mock(Plugin.class);
        client = mock(BotApiClient.class);
        player = mock(Player.class);
        source = mock(CommandSourceStack.class);
        scheduler = mock(BukkitScheduler.class);

        Server server = mock(Server.class);

        when(source.getSender()).thenReturn(player);
        when(player.getUniqueId()).thenReturn(PLAYER_ID);
        when(player.getName()).thenReturn(PLAYER_NAME);
        when(plugin.isEnabled()).thenReturn(true);
        when(plugin.getServer()).thenReturn(server);
        when(server.getScheduler()).thenReturn(scheduler);

        doAnswer(invocation -> {
            Runnable task = invocation.getArgument(1);
            task.run();
            return null;
        }).when(scheduler).runTask(eq(plugin), any(Runnable.class));

        cooldown = new Cooldown(Duration.ofSeconds(10), () -> 0L);
    }
}
