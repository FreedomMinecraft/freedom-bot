package ru.freedomminecraft.plugin.command;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

import java.time.Duration;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import org.bukkit.Server;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitScheduler;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.papermc.paper.command.brigadier.CommandSourceStack;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;

import ru.freedomminecraft.plugin.api.BotApiClient;
import ru.freedomminecraft.plugin.api.PingResult;

class BotPingCommandTest {

    private static final UUID PLAYER_ID = UUID.randomUUID();

    private Plugin plugin;
    private BotApiClient client;
    private Player player;
    private CommandSourceStack source;
    private BukkitScheduler scheduler;
    private Cooldown cooldown;
    private BotPingCommand command;

    @BeforeEach
    void setUp() {
        plugin = mock(Plugin.class);
        client = mock(BotApiClient.class);
        player = mock(Player.class);
        source = mock(CommandSourceStack.class);
        scheduler = mock(BukkitScheduler.class);

        Server server = mock(Server.class);

        when(source.getSender()).thenReturn(player);
        when(player.getUniqueId()).thenReturn(PLAYER_ID);
        when(plugin.isEnabled()).thenReturn(true);
        when(plugin.getServer()).thenReturn(server);
        when(server.getScheduler()).thenReturn(scheduler);

        doAnswer(invocation -> {
            Runnable task = invocation.getArgument(1);
            task.run();
            return null;
        }).when(scheduler).runTask(eq(plugin), any(Runnable.class));

        cooldown = new Cooldown(Duration.ofSeconds(10), () -> 0L);
        command = new BotPingCommand(plugin, Optional.of(client), cooldown);
    }

    @Test
    void rejectsWhenClientIsMissing() {
        BotPingCommand withoutClient =
            new BotPingCommand(plugin, Optional.empty(), cooldown);

        withoutClient.execute(source, new String[0]);

        verify(player).sendMessage(Component.text(
            "Связь с ботом не настроена: заполните api-key в config.yml.",
            NamedTextColor.RED));

        verifyNoInteractions(scheduler);
    }

    @Test
    void rejectsPlayerOnCooldown() {
        cooldown.tryUse(PLAYER_ID);

        command.execute(source, new String[0]);

        verify(player).sendMessage(Component.text(
            "Подождите ещё 10 с.", NamedTextColor.YELLOW));

        verify(client, never()).ping();
    }

    @Test
    void allowsConsoleSender() {
        CommandSender console = mock(CommandSender.class);
        when(source.getSender()).thenReturn(console);
        when(client.ping()).thenReturn(
            CompletableFuture.completedFuture(PingResult.OK));

        command.execute(source, new String[0]);

        verify(client).ping();
        verify(console).sendMessage(Component.text(
            PingResult.OK.message(), NamedTextColor.GREEN));
    }

    @Test
    void sendsSuccessMessage() {
        when(client.ping()).thenReturn(
            CompletableFuture.completedFuture(PingResult.OK));

        command.execute(source, new String[0]);

        verify(client).ping();

        verify(player).sendMessage(Component.text(
            "Проверяю связь с ботом...", NamedTextColor.GRAY));

        verify(player).sendMessage(Component.text(
            PingResult.OK.message(), NamedTextColor.GREEN));
    }

    @Test
    void sendsErrorMessage() {
        when(client.ping()).thenReturn(
            CompletableFuture.completedFuture(PingResult.UNAVAILABLE));

        command.execute(source, new String[0]);

        verify(player).sendMessage(Component.text(
            PingResult.UNAVAILABLE.message(), NamedTextColor.RED));
    }

    @Test
    void ignoresReplyWhenPluginDisabled() {
        CompletableFuture<PingResult> response = new CompletableFuture<>();
        when(client.ping()).thenReturn(response);

        command.execute(source, new String[0]);

        when(plugin.isEnabled()).thenReturn(false);
        response.complete(PingResult.OK);

        verify(client).ping();
        verify(plugin).isEnabled();
        verifyNoInteractions(scheduler);
        verify(player, never()).sendMessage(Component.text(
            PingResult.OK.message(), NamedTextColor.GREEN));
    }

    @Test
    void returnsRequiredPermission() {
        assertEquals("freedombot.ping", command.permission());
    }
}
