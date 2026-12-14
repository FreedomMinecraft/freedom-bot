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
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import io.papermc.paper.command.brigadier.CommandSourceStack;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;

import ru.freedomminecraft.plugin.api.BotApiClient;
import ru.freedomminecraft.plugin.api.LinkReply;

class TgLinkCommandTest {

    private static final UUID PLAYER_ID = UUID.randomUUID();
    private static final String PLAYER_NAME = "Steve";
    private static final String CODE = "K7M2QX";

    private Plugin plugin;
    private BotApiClient client;
    private Player player;
    private CommandSourceStack source;
    private BukkitScheduler scheduler;
    private Cooldown cooldown;
    private TgLinkCommand command;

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
        command = new TgLinkCommand(plugin, Optional.of(client), cooldown);
    }

    @Test
    void rejectsConsoleSender() {
        CommandSender console = mock(CommandSender.class);
        when(source.getSender()).thenReturn(console);

        command.execute(source, new String[]{CODE});

        verify(console).sendMessage(Component.text(
            "Эту команду вводит игрок на сервере.",
            NamedTextColor.RED));

        verifyNoInteractions(client);
    }

    @Test
    void rejectsMissingCode() {
        command.execute(source, new String[0]);

        verify(player).sendMessage(Component.text(
            "Использование: /tglink <код>. Код выдает Telegram-бот по команде /link.",
            NamedTextColor.YELLOW));

        verifyNoInteractions(client);
    }

    @Test
    void rejectsExtraArguments() {
        command.execute(source, new String[]{CODE, "extra"});

        verify(player).sendMessage(Component.text(
            "Использование: /tglink <код>. Код выдает Telegram-бот по команде /link.",
            NamedTextColor.YELLOW));

        verifyNoInteractions(client);
    }

    @Test
    void rejectsWhenClientIsMissing() {
        TgLinkCommand withoutClient =
            new TgLinkCommand(plugin, Optional.empty(), cooldown);

        withoutClient.execute(source, new String[]{CODE});

        verify(player).sendMessage(Component.text(
            LinkReply.UNAVAILABLE.message(), NamedTextColor.RED));

        verifyNoInteractions(scheduler);
    }

    @Test
    void rejectsPlayerOnCooldown() {
        cooldown.tryUse(PLAYER_ID);

        command.execute(source, new String[]{CODE});

        verify(player).sendMessage(Component.text(
            "Подождите еще 10 с.", NamedTextColor.YELLOW));

        verifyNoInteractions(client);
    }

    @Test
    void sendsCodeAndPlayerDataAndRequestsConfirmation() {
        CompletableFuture<LinkReply> response = new CompletableFuture<>();

        when(client.link(CODE, PLAYER_ID, PLAYER_NAME))
            .thenReturn(response);

        command.execute(source, new String[]{CODE});

        verify(client).link(CODE, PLAYER_ID, PLAYER_NAME);

        verify(player).sendMessage(Component.text(
            "Проверяю код...", NamedTextColor.GRAY));

        verifyNoInteractions(scheduler);

        response.complete(LinkReply.CONFIRM_SENT);

        verify(player).sendMessage(Component.text(
            LinkReply.CONFIRM_SENT.message(), NamedTextColor.GREEN));
    }

    @ParameterizedTest
    @EnumSource(value = LinkReply.class,
        mode = EnumSource.Mode.EXCLUDE,
        names = "CONFIRM_SENT")
    void sendsErrorMessage(LinkReply reply) {
        when(client.link(CODE, PLAYER_ID, PLAYER_NAME))
            .thenReturn(CompletableFuture.completedFuture(reply));

        command.execute(source, new String[]{CODE});

        verify(client).link(CODE, PLAYER_ID, PLAYER_NAME);

        verify(player).sendMessage(Component.text(
            reply.message(), NamedTextColor.RED));
    }

    @Test
    void ignoresReplyWhenPluginDisabled() {
        CompletableFuture<LinkReply> response = new CompletableFuture<>();

        when(client.link(CODE, PLAYER_ID, PLAYER_NAME))
            .thenReturn(response);

        command.execute(source, new String[]{CODE});

        when(plugin.isEnabled()).thenReturn(false);
        response.complete(LinkReply.CONFIRM_SENT);

        verify(client).link(CODE, PLAYER_ID, PLAYER_NAME);
        verify(plugin).isEnabled();
        verifyNoInteractions(scheduler);

        verify(player, never()).sendMessage(Component.text(
            LinkReply.CONFIRM_SENT.message(), NamedTextColor.GREEN));
    }

    @Test
    void returnsRequiredPermission() {
        assertEquals("freedombot.link", command.permission());
    }
}
