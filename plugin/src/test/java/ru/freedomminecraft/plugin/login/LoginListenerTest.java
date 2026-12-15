package ru.freedomminecraft.plugin.login;

import static org.junit.jupiter.api.Assertions.*;

import java.lang.reflect.Proxy;
import java.net.InetSocketAddress;
import java.net.URI;
import java.time.Duration;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Logger;
import static org.mockito.Mockito.*;

import org.bukkit.entity.Entity;
import org.bukkit.entity.Item;
import org.bukkit.entity.Projectile;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerItemHeldEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import com.destroystokyo.paper.event.player.PlayerRecipeBookClickEvent;
import io.papermc.paper.chat.ChatRenderer;
import io.papermc.paper.event.player.AsyncChatEvent;
import net.kyori.adventure.chat.SignedMessage;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.block.Block;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.InventoryView;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import ru.freedomminecraft.plugin.api.BotApiClient;

class LoginListenerTest {
    private static final UUID PLAYER_ID = UUID.fromString("11111111-2222-3333-4444-555555555555");
    private static final String IP = "127.0.0.1";

    private final LoginCheckService service = new LoginCheckService(new WaitingEnvironment(),
        new BotApiClient(URI.create("http://" + IP + ":0"), "test-key", Duration.ofSeconds(1),
            Logger.getLogger(LoginListenerTest.class.getName())));
    private final LoginListener listener = new LoginListener(service);
    private final Player player = playerWithAddress(new InetSocketAddress(IP, 25565));

    @AfterEach
    void clear() {
        service.clear();
    }

    @Test
    void joiningStartsTheCheckAndQuittingClearsIt() {
        join(player);
        assertTrue(service.isFrozen(PLAYER_ID));

        listener.onQuit(new PlayerQuitEvent(
            player, Component.empty(), PlayerQuitEvent.QuitReason.DISCONNECTED
        ));
        assertFalse(service.isFrozen(PLAYER_ID));
    }

    @Test
    void joiningWithoutAResolvedAddressDoesNotStartTheCheck() {
        join(playerWithAddress(null));
        assertFalse(service.isFrozen(PLAYER_ID));

        join(playerWithAddress(InetSocketAddress.createUnresolved("unresolved.invalid", 25565)));
        assertFalse(service.isFrozen(PLAYER_ID));
    }

    @Test
    void frozenPlayerCannotChangeCoordinatesButKeepsNewViewAngles() {
        join(player);
        World world = (World) Proxy.newProxyInstance(World.class.getClassLoader(),
            new Class<?>[] { World.class }, (proxy, method, args) -> switch (method.getName()) {
                case "equals" -> proxy == args[0];
                default -> throw new UnsupportedOperationException(method.getName());
            });
        Location from = new Location(world, 10.1, 64, 20.1, 15, 5);
        Location to = new Location(world, 10.2, 64, 20.3, 70, 25);
        PlayerMoveEvent event = new PlayerMoveEvent(player, from, to);

        listener.onMove(event);

        assertEquals(new Location(world, 10.1, 64, 20.1, 70, 25), event.getTo());
        assertEquals(new Location(world, 10.1, 64, 20.1, 15, 5), from);
    }

    @Test
    void frozenPlayerCanLookAroundWithoutMoving() {
        join(player);
        Location from = new Location(null, 10, 64, 20, 15, 5);
        Location to = new Location(null, 10, 64, 20, 70, 25);
        PlayerMoveEvent event = new PlayerMoveEvent(player, from, to);

        listener.onMove(event);

        assertSame(to, event.getTo());
        assertFalse(event.isCancelled());
    }

    @Test
    void frozenPlayerCannotSendChat() {
        join(player);
        AsyncChatEvent event = chatEvent();

        listener.onChat(event);

        assertTrue(event.isCancelled());
    }

    @Test
    void releasedPlayerCanMoveAndChat() {
        join(player);
        service.end(PLAYER_ID);
        Location from = new Location(null, 10, 64, 20);
        Location to = new Location(null, 11, 64, 20);
        PlayerMoveEvent movement = new PlayerMoveEvent(player, from, to);
        AsyncChatEvent chat = chatEvent();

        listener.onMove(movement);
        listener.onChat(chat);

        assertSame(to, movement.getTo());
        assertFalse(movement.isCancelled());
        assertFalse(chat.isCancelled());
    }

    @Test
    void frozenPlayerCannotRunCommandsInteractBreakBlocksOrClickInventory() {
        join(player);
        assertGameplayEventsCancelled(true);

        service.end(PLAYER_ID);
        assertGameplayEventsCancelled(false);
    }

    @Test
    void recipeBookClicksAreBlockedOnlyDuringTheCheck() {
        join(player);
        var recipe = NamespacedKey.minecraft("crafting_table");
        for (boolean shiftClick : new boolean[] { false, true }) {
            var frozenClick = new PlayerRecipeBookClickEvent(player, recipe, shiftClick);
            listener.onRecipeBookClick(frozenClick);
            assertTrue(frozenClick.isCancelled());
        }

        service.end(PLAYER_ID);
        var releasedClick = new PlayerRecipeBookClickEvent(player, recipe, true);
        listener.onRecipeBookClick(releasedClick);
        assertFalse(releasedClick.isCancelled());
    }

    private void assertGameplayEventsCancelled(boolean expected) {
        var command = new PlayerCommandPreprocessEvent(player, "/test", Set.of());
        listener.onCommand(command);
        assertEquals(expected, command.isCancelled());

        Block block = (Block) Proxy.newProxyInstance(Block.class.getClassLoader(),
            new Class<?>[] { Block.class },
            (proxy, method, args) -> { throw new UnsupportedOperationException(method.getName()); });
        var interact = new PlayerInteractEvent(player, Action.RIGHT_CLICK_BLOCK, null,
            block, org.bukkit.block.BlockFace.UP);
        listener.onInteract(interact);
        assertEquals(expected, interact.isCancelled());

        var breakBlock = new BlockBreakEvent(block, player);
        listener.onBreakBlock(breakBlock);
        assertEquals(expected, breakBlock.isCancelled());

        InventoryView view = (InventoryView) Proxy.newProxyInstance(InventoryView.class.getClassLoader(),
            new Class<?>[] { InventoryView.class }, (proxy, method, args) -> switch (method.getName()) {
                case "convertSlot" -> args[0];
                case "getPlayer" -> player;
                default -> throw new UnsupportedOperationException(method.getName());
            });
        var click = new InventoryClickEvent(view, InventoryType.SlotType.CONTAINER, 0,
            ClickType.LEFT, InventoryAction.PICKUP_ALL);
        listener.onInventoryClick(click);
        assertEquals(expected, click.isCancelled());
    }

    private void join(Player joiningPlayer) {
        listener.onJoin(new PlayerJoinEvent(joiningPlayer, Component.empty()));
    }

    private AsyncChatEvent chatEvent() {
        Component message = Component.text("test");
        return new AsyncChatEvent(true, player, Set.of(), ChatRenderer.defaultRenderer(),
            message, message, SignedMessage.system("test", null));
    }

    private static Player playerWithAddress(InetSocketAddress address) {
        return (Player) Proxy.newProxyInstance(Player.class.getClassLoader(), new Class<?>[] { Player.class },
            (proxy, method, args) -> switch (method.getName()) {
                case "getUniqueId" -> PLAYER_ID;
                case "getAddress" -> address;
                default -> throw new UnsupportedOperationException(method.getName());
            });
    }

    // Keep the check pending so the listener can be tested independently of HTTP responses.
    private static final class WaitingEnvironment implements LoginCheckService.Environment {
        @Override public void execute(Runnable action) {}

        @Override public Runnable schedule(Runnable action, long ticks) {
            throw new AssertionError("Listener tests should not start timers");
        }

        @Override public boolean isOnline(UUID playerId) { return true; }
        @Override public void message(UUID playerId, String message) {}
        @Override public void kick(UUID playerId, String message) {}
        @Override public Logger logger() { return Logger.getLogger(LoginListenerTest.class.getName()); }
    }

    @Test
    void damageIsBlockedOnlyDuringCheck() {
        var other = mock(Player.class);
        when(other.getUniqueId()).thenReturn(UUID.randomUUID());

        var arrow = mock(Projectile.class);
        when(arrow.getShooter()).thenReturn(player);

        join(player);

        checkHit(other, player, true);
        checkHit(player, other, true);
        checkHit(arrow, other, true);

        service.end(PLAYER_ID);

        checkHit(other, player, false);
        checkHit(player, other, false);
        checkHit(arrow, other, false);
    }

    private void checkHit(Entity attacker, Player victim, boolean blocked) {
        var hit = mock(EntityDamageByEntityEvent.class);

        when(hit.getEntity()).thenReturn(victim);
        when(hit.getDamager()).thenReturn(attacker);

        listener.onDamage(hit);

        verify(hit, times(blocked ? 1 : 0)).setCancelled(true);
    }

    @Test
    void interactionAndSlotChangeAreBlockedOnlyDuringCheck() {
        join(player);
        checkActions(true);

        service.end(PLAYER_ID);
        checkActions(false);
    }

    private void checkActions(boolean blocked) {
        var interact = new PlayerInteractEntityEvent(
            player, mock(Entity.class));

        listener.onInteractEntity(interact);
        assertEquals(blocked, interact.isCancelled());

        var held = new PlayerItemHeldEvent(player, 0, 1);

        listener.onHeldItem(held);
        assertEquals(blocked, held.isCancelled());

        var item = mock(Item.class);

        var drop = new PlayerDropItemEvent(player, item);

        listener.onDropItem(drop);
        assertEquals(blocked, drop.isCancelled());

        var pickup = new EntityPickupItemEvent(player, item, 0);

        listener.onPickupItem(pickup);
        assertEquals(blocked, pickup.isCancelled());

        var swap = new PlayerSwapHandItemsEvent(player, null, null);

        listener.onSwapHands(swap);
        assertEquals(blocked, swap.isCancelled());

        var view = mock(InventoryView.class);
        when(view.getPlayer()).thenReturn(player);

        var open = new InventoryOpenEvent(view);

        listener.onInventoryOpen(open);
        assertEquals(blocked, open.isCancelled());
    }
}
