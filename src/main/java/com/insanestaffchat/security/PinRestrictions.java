package com.insanestaffchat.security;

import com.insanestaffchat.InsaneStaffChat;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.Cancellable;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.hanging.HangingBreakByEntityEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractAtEntityEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.event.vehicle.VehicleDamageEvent;

/** Everything a staff member is blocked from doing until the PIN is verified. */
public final class PinRestrictions implements Listener {
    private final InsaneStaffChat plugin;

    public PinRestrictions(InsaneStaffChat plugin) { this.plugin = plugin; }

    private boolean locked(Entity entity) {
        return entity instanceof Player p && !plugin.pins().isAuthenticated(p);
    }

    private void block(Cancellable event, Entity who) {
        if (locked(who)) event.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void move(PlayerMoveEvent e) {
        if (locked(e.getPlayer()) && e.hasChangedPosition()) e.setTo(e.getFrom());
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void command(PlayerCommandPreprocessEvent e) {
        if (!locked(e.getPlayer())) return;
        e.setCancelled(true);
        e.getPlayer().sendMessage(plugin.messages().get("pin-required"));
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void chat(AsyncPlayerChatEvent e) { block(e, e.getPlayer()); }

    @EventHandler(priority = EventPriority.LOWEST)
    public void interact(PlayerInteractEvent e) { block(e, e.getPlayer()); }

    @EventHandler(priority = EventPriority.LOWEST)
    public void interactEntity(PlayerInteractEntityEvent e) { block(e, e.getPlayer()); }

    @EventHandler(priority = EventPriority.LOWEST)
    public void interactAtEntity(PlayerInteractAtEntityEvent e) { block(e, e.getPlayer()); }

    @EventHandler(priority = EventPriority.LOWEST)
    public void breakBlock(BlockBreakEvent e) { block(e, e.getPlayer()); }

    @EventHandler(priority = EventPriority.LOWEST)
    public void placeBlock(BlockPlaceEvent e) { block(e, e.getPlayer()); }

    @EventHandler(priority = EventPriority.LOWEST)
    public void attack(EntityDamageByEntityEvent e) {
        Entity damager = e.getDamager();
        if (damager instanceof Projectile projectile && projectile.getShooter() instanceof Player shooter) {
            damager = shooter;
        }
        block(e, damager);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void breakHanging(HangingBreakByEntityEvent e) { block(e, e.getRemover()); }

    @EventHandler(priority = EventPriority.LOWEST)
    public void damageVehicle(VehicleDamageEvent e) { block(e, e.getAttacker()); }

    @EventHandler(priority = EventPriority.LOWEST)
    public void drop(PlayerDropItemEvent e) { block(e, e.getPlayer()); }

    @EventHandler(priority = EventPriority.LOWEST)
    public void swapHands(PlayerSwapHandItemsEvent e) { block(e, e.getPlayer()); }

    @EventHandler(priority = EventPriority.LOWEST)
    public void pickup(EntityPickupItemEvent e) { block(e, e.getEntity()); }

    // The keypad's own click handler still runs; it does not ignore cancelled events.
    @EventHandler(priority = EventPriority.LOWEST)
    public void click(InventoryClickEvent e) { block(e, e.getWhoClicked()); }

    @EventHandler(priority = EventPriority.LOWEST)
    public void drag(InventoryDragEvent e) { block(e, e.getWhoClicked()); }

    @EventHandler(priority = EventPriority.LOWEST)
    public void openInventory(InventoryOpenEvent e) {
        if (!plugin.pins().isKeypad(e.getInventory())) block(e, e.getPlayer());
    }
}
