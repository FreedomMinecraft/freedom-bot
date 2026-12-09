package ru.freedomminecraft.plugin.login;

import java.net.InetSocketAddress;

import io.papermc.paper.event.player.AsyncChatEvent;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.Location;
import org.bukkit.event.player.PlayerMoveEvent;

public final class LoginListener implements Listener{
    private final LoginCheckService loginChecks;

    public LoginListener(LoginCheckService loginChecks) {
        this.loginChecks = loginChecks;
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        InetSocketAddress address = player.getAddress();
        if (address == null || address.getAddress() == null) {
            return;
        }

        String ip = address.getAddress().getHostAddress();
        loginChecks.begin(player.getUniqueId(), ip);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        loginChecks.end(event.getPlayer().getUniqueId());
    }

    @EventHandler(ignoreCancelled = true)
    public void onChat(AsyncChatEvent event) {
        if (loginChecks.isFrozen(event.getPlayer().getUniqueId())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onMove(PlayerMoveEvent event) {
        if (!loginChecks.isFrozen(event.getPlayer().getUniqueId())) {
            return;
        }

        Location from = event.getFrom();
        Location to = event.getTo();
        if (to == null) {
            return;
        }

        if (from.getX() != to.getX()
            || from.getY() != to.getY()
            || from.getZ() != to.getZ()) {
            Location fixed = from.clone();
            fixed.setYaw(to.getYaw());
            fixed.setPitch(to.getPitch());
            event.setTo(fixed);
        }
    }
}
