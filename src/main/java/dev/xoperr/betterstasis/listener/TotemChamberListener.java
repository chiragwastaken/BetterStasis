package dev.xoperr.betterstasis.listener;

import dev.xoperr.betterstasis.BetterStasisPlugin;
import dev.xoperr.betterstasis.handler.EconomyHandler;
import dev.xoperr.betterstasis.handler.TeleportHandler;
import dev.xoperr.betterstasis.handler.TotemBindingHandler;
import dev.xoperr.betterstasis.util.AllowedPlayersUtil;
import dev.xoperr.betterstasis.util.FeedbackUtil;
import dev.xoperr.betterstasis.util.TotemDataUtil;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.entity.EntityResurrectEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

/**
 * Listener for totem chambers: the totem equivalent of the pearl system.
 *
 * <ul>
 *   <li>Shift + Right-Click with a totem binds that physical totem to the
 *       aimed-at chamber block (see {@link TotemBindingHandler}).</li>
 *   <li>If that exact totem pops ({@link EntityResurrectEvent}) while it is in
 *       its owner's hand, the owner teleports to the chamber. A totem in
 *       someone else's hand popping does nothing special.</li>
 *   <li>Dropping the bound totem removes the binding, as does another player
 *       picking it up / taking it from a container.</li>
 * </ul>
 */
public class TotemChamberListener implements Listener {

    private final BetterStasisPlugin plugin;

    public TotemChamberListener(BetterStasisPlugin plugin) {
        this.plugin = plugin;
    }

    private boolean isTotemChamberEnabled() {
        return plugin.getConfig().getBoolean("settings.totem-chamber.enabled", true);
    }

    /**
     * Handle SHIFT + RIGHT-CLICK with a totem for binding it to a chamber.
     */
    @EventHandler(priority = EventPriority.HIGH)
    public void onPlayerInteract(PlayerInteractEvent event) {
        Player player = event.getPlayer();
        ItemStack item = event.getItem();

        // Only totems can be bound to a chamber
        if (item == null || item.getType() != Material.TOTEM_OF_UNDYING) {
            return;
        }

        // Check if player is sneaking (shift)
        if (!player.isSneaking()) {
            return;
        }

        // Check for right-click action
        if (event.getAction() != Action.RIGHT_CLICK_AIR &&
            event.getAction() != Action.RIGHT_CLICK_BLOCK) {
            return;
        }

        // PlayerInteractEvent fires once per hand. If a totem is held in both
        // hands, only handle the main-hand event so one click binds only once.
        if (event.getHand() == EquipmentSlot.OFF_HAND) {
            ItemStack mainHand = player.getInventory().getItemInMainHand();
            if (mainHand != null && mainHand.getType() == Material.TOTEM_OF_UNDYING) {
                return;
            }
        }

        if (!isTotemChamberEnabled()) {
            return;
        }

        // Only allowed usernames may use stasis features (allowed-players.json).
        // Everyone else keeps vanilla totem behaviour.
        if (!AllowedPlayersUtil.isAllowed(player)) {
            return;
        }

        // Cancel the event so the click does not interact with the chamber block
        // (e.g. opening a chest used as part of the chamber)
        event.setCancelled(true);

        TotemBindingHandler.handleBinding(player, item, event.getClickedBlock());
    }

    /**
     * Handle a totem popping. The event is initially cancelled when the entity
     * has no totem, so ignoreCancelled makes this run only for a real pop;
     * {@code getHand()} then tells us which totem is being consumed.
     */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onEntityResurrect(EntityResurrectEvent event) {
        if (!(event.getEntity() instanceof Player player)) {
            return;
        }

        if (!isTotemChamberEnabled()) {
            return;
        }

        // Only allowed usernames may use stasis features (allowed-players.json).
        // The totem still pops normally (vanilla save); it just never teleports.
        if (!AllowedPlayersUtil.isAllowed(player)) {
            return;
        }

        EquipmentSlot hand = event.getHand();
        if (hand == null) {
            return; // No totem in hand: nothing will pop
        }

        ItemStack totem = hand == EquipmentSlot.HAND
            ? player.getInventory().getItemInMainHand()
            : player.getInventory().getItemInOffHand();

        if (!TotemDataUtil.hasBoundTotem(totem)) {
            return; // Ordinary totem pop: vanilla behaviour only
        }

        // Only the player who bound this exact totem can trigger the chamber.
        // If it ended up in someone else's hand, strip the binding: giving the
        // totem away removes its chamber ability.
        if (!TotemDataUtil.isTotemOwner(totem, player.getUniqueId())) {
            TotemDataUtil.clearBinding(totem);
            return;
        }

        if (!player.hasPermission("betterstasis.totem")) {
            return;
        }

        Location destination = TotemDataUtil.getBoundLocation(totem);
        if (destination == null) {
            return;
        }

        // Same safety rules as pearl teleports
        if (!TeleportHandler.isSafeLocation(destination)) {
            boolean cancelIfUnsafe = plugin.getConfig()
                .getBoolean("settings.teleport.cancel-if-unsafe", true);
            if (cancelIfUnsafe) {
                FeedbackUtil.sendMessage(player,
                    "Totem chamber destination is unsafe! Teleport cancelled.",
                    FeedbackUtil.MessageType.ERROR);
                return;
            }
        }

        Location originalLoc = player.getLocation().clone();

        // Charge for the teleport if economy is enabled (refund if it fails)
        boolean charged = false;
        double teleportCost = 0.0;
        if (EconomyHandler.isEconomyEnabled()) {
            teleportCost = EconomyHandler.calculateTeleportCost(originalLoc, destination);
            if (!EconomyHandler.chargeTeleport(player, originalLoc, destination)) {
                return;
            }
            charged = true;
        }
        final boolean wasCharged = charged;
        final double cost = teleportCost;
        final Location dest = destination.clone();

        // Teleport one tick later, after vanilla has applied the totem save
        // (health/effects/consumption). The Bukkit scheduler is used (like
        // the rest of this plugin) so the totem path also works on Spigot,
        // not just Paper's entity scheduler.
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (!player.isOnline() || player.isDead()) {
                refund(player, cost, wasCharged);
                return;
            }

            boolean success = player.teleport(dest, PlayerTeleportEvent.TeleportCause.PLUGIN);
            if (success) {
                FeedbackUtil.sendMessage(player,
                    "Your bound totem teleported you to your totem chamber!",
                    FeedbackUtil.MessageType.SUCCESS);
                FeedbackUtil.playSound(player, Sound.ITEM_TOTEM_USE, 1.0f, 1.0f);
                FeedbackUtil.spawnParticles(dest, Particle.TOTEM_OF_UNDYING, 50);
                FeedbackUtil.spawnParticles(dest, Particle.PORTAL, 50);
                FeedbackUtil.spawnParticles(originalLoc, Particle.PORTAL, 30);
            } else {
                refund(player, cost, wasCharged);
                FeedbackUtil.sendMessage(player,
                    "Totem chamber teleport failed!",
                    FeedbackUtil.MessageType.ERROR);
            }
        }, 1L);
    }

    private void refund(Player player, double cost, boolean wasCharged) {
        if (wasCharged && EconomyHandler.isEconomyEnabled()) {
            EconomyHandler.refundTeleport(player, cost);
        }
    }

    /**
     * Dropping a bound totem removes its chamber binding immediately, so
     * picking it back up afterwards does not restore the ability.
     */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlayerDropItem(PlayerDropItemEvent event) {
        Item itemDrop = event.getItemDrop();
        ItemStack stack = itemDrop.getItemStack();

        if (TotemDataUtil.hasBoundTotem(stack)) {
            TotemDataUtil.clearBinding(stack);
            itemDrop.setItemStack(stack);
            FeedbackUtil.sendMessage(event.getPlayer(),
                "Totem binding removed (you dropped the bound totem).",
                FeedbackUtil.MessageType.INFO);
        }
    }

    /**
     * If someone other than the owner picks up a bound totem, the binding is
     * stripped: giving the totem to someone else removes the ability.
     */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onEntityPickupItem(EntityPickupItemEvent event) {
        if (!(event.getEntity() instanceof Player player)) {
            return;
        }

        ItemStack stack = event.getItem().getItemStack();
        if (TotemDataUtil.clearBindingIfNotOwner(stack, player.getUniqueId())) {
            event.getItem().setItemStack(stack);
        }
    }

    /**
     * Container transfers (chests etc.) do not fire a pickup event, so after
     * an inventory click involving a bound totem, re-scan the player's
     * inventory on the next tick and strip any binding they do not own.
     */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }

        ItemStack current = event.getCurrentItem();
        ItemStack cursor = event.getCursor();
        boolean involvesBoundTotem = TotemDataUtil.hasBoundTotem(current)
            || TotemDataUtil.hasBoundTotem(cursor);
        if (!involvesBoundTotem) {
            return;
        }

        Bukkit.getScheduler().runTaskLater(plugin, () -> clearForeignBoundTotems(player), 1L);
    }

    private void clearForeignBoundTotems(Player player) {
        PlayerInventory inventory = player.getInventory();

        for (int slot = 0; slot < inventory.getSize(); slot++) {
            ItemStack item = inventory.getItem(slot);
            if (TotemDataUtil.clearBindingIfNotOwner(item, player.getUniqueId())) {
                inventory.setItem(slot, item);
            }
        }

        // getItem(slot) covers the off hand on modern versions, but set it
        // explicitly as well in case a version exposes it separately
        ItemStack offHand = inventory.getItemInOffHand();
        if (TotemDataUtil.clearBindingIfNotOwner(offHand, player.getUniqueId())) {
            inventory.setItemInOffHand(offHand);
        }
    }
}
