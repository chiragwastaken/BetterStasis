package dev.xoperr.betterstasis.util;

import dev.xoperr.betterstasis.BetterStasisPlugin;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Utility class for managing totem chamber data on a Totem of Undying using
 * PersistentDataContainer. This mirrors {@link PearlDataUtil} for fishing rods:
 * the binding lives on the physical item itself, so it survives restarts and
 * storage in chests, and it disappears only when the item is consumed, dropped
 * or given to another player (see TotemChamberListener).
 */
public class TotemDataUtil {

    // PDC keys for storing the totem chamber location in the totem item
    private static final NamespacedKey TOTEM_X_KEY =
        new NamespacedKey(BetterStasisPlugin.getInstance(), "totem_x");
    private static final NamespacedKey TOTEM_Y_KEY =
        new NamespacedKey(BetterStasisPlugin.getInstance(), "totem_y");
    private static final NamespacedKey TOTEM_Z_KEY =
        new NamespacedKey(BetterStasisPlugin.getInstance(), "totem_z");
    private static final NamespacedKey TOTEM_WORLD_KEY =
        new NamespacedKey(BetterStasisPlugin.getInstance(), "totem_world");
    private static final NamespacedKey TOTEM_YAW_KEY =
        new NamespacedKey(BetterStasisPlugin.getInstance(), "totem_yaw");
    private static final NamespacedKey TOTEM_PITCH_KEY =
        new NamespacedKey(BetterStasisPlugin.getInstance(), "totem_pitch");
    private static final NamespacedKey TOTEM_OWNER_KEY =
        new NamespacedKey(BetterStasisPlugin.getInstance(), "totem_owner");
    private static final NamespacedKey TOTEM_INFO_SHOWN_KEY =
        new NamespacedKey(BetterStasisPlugin.getInstance(), "totem_info_shown");

    /**
     * Bind a totem chamber location to a totem item.
     *
     * @param totem    The totem to bind the location to
     * @param location The chamber location to bind
     * @param ownerUUID The UUID of the player binding the totem. Only this
     *                  player can trigger the chamber teleport with it.
     */
    public static void bindTotemLocation(ItemStack totem, Location location, UUID ownerUUID) {
        if (totem == null || totem.getType() != Material.TOTEM_OF_UNDYING) {
            return;
        }

        ItemMeta meta = totem.getItemMeta();
        if (meta == null) return;

        PersistentDataContainer pdc = meta.getPersistentDataContainer();

        // Store location data in PDC
        pdc.set(TOTEM_X_KEY, PersistentDataType.DOUBLE, location.getX());
        pdc.set(TOTEM_Y_KEY, PersistentDataType.DOUBLE, location.getY());
        pdc.set(TOTEM_Z_KEY, PersistentDataType.DOUBLE, location.getZ());
        pdc.set(TOTEM_WORLD_KEY, PersistentDataType.STRING,
                location.getWorld().getName());
        pdc.set(TOTEM_YAW_KEY, PersistentDataType.FLOAT, location.getYaw());
        pdc.set(TOTEM_PITCH_KEY, PersistentDataType.FLOAT, location.getPitch());

        // Set owner: the chamber only works for the player who bound this totem
        pdc.set(TOTEM_OWNER_KEY, PersistentDataType.STRING, ownerUUID.toString());

        // Check if totem information should be displayed
        boolean showInfo = BetterStasisPlugin.getInstance()
            .getConfig().getBoolean("settings.totem-chamber.show-information", false);

        if (showInfo) {
            // Update lore to show it's bound
            List<String> lore = new ArrayList<>();
            lore.add(ChatColor.GOLD + "Bound Totem Chamber");
            lore.add(ChatColor.GRAY + String.format("X: %.1f Y: %.1f Z: %.1f",
                location.getX(), location.getY(), location.getZ()));
            lore.add(ChatColor.DARK_GRAY + location.getWorld().getName());

            meta.setLore(lore);

            // Add enchantment glint for visual indicator (no fake enchant needed)
            meta.setEnchantmentGlintOverride(true);

            // Remember that we added the information so it can be removed again,
            // even if the config value changed in the meantime
            pdc.set(TOTEM_INFO_SHOWN_KEY, PersistentDataType.BYTE, (byte) 1);
        } else {
            pdc.remove(TOTEM_INFO_SHOWN_KEY);
        }

        totem.setItemMeta(meta);
    }

    /**
     * Check if a totem item is bound to a totem chamber.
     *
     * @param totem The item to check
     * @return true if the item is a bound totem, false otherwise
     */
    public static boolean hasBoundTotem(ItemStack totem) {
        if (totem == null || totem.getType() != Material.TOTEM_OF_UNDYING) {
            return false;
        }

        ItemMeta meta = totem.getItemMeta();
        if (meta == null) return false;

        PersistentDataContainer pdc = meta.getPersistentDataContainer();
        return pdc.has(TOTEM_X_KEY, PersistentDataType.DOUBLE);
    }

    /**
     * Retrieve the bound chamber location from a totem.
     *
     * @param totem The totem to retrieve the location from
     * @return The bound location, or null if no binding exists or world doesn't exist
     */
    public static Location getBoundLocation(ItemStack totem) {
        if (!hasBoundTotem(totem)) return null;

        ItemMeta meta = totem.getItemMeta();
        if (meta == null) return null;

        PersistentDataContainer pdc = meta.getPersistentDataContainer();

        String worldName = pdc.get(TOTEM_WORLD_KEY, PersistentDataType.STRING);
        if (worldName == null) return null;

        World world = Bukkit.getWorld(worldName);
        if (world == null) return null; // World no longer exists

        double x = pdc.getOrDefault(TOTEM_X_KEY, PersistentDataType.DOUBLE, 0.0);
        double y = pdc.getOrDefault(TOTEM_Y_KEY, PersistentDataType.DOUBLE, 0.0);
        double z = pdc.getOrDefault(TOTEM_Z_KEY, PersistentDataType.DOUBLE, 0.0);
        float yaw = pdc.getOrDefault(TOTEM_YAW_KEY, PersistentDataType.FLOAT, 0.0F);
        float pitch = pdc.getOrDefault(TOTEM_PITCH_KEY, PersistentDataType.FLOAT, 0.0F);

        return new Location(world, x, y, z, yaw, pitch);
    }

    /**
     * Clear the chamber binding from a totem (e.g. when it is dropped or
     * picked up by a player who is not its owner).
     *
     * @param totem The totem to clear the binding from
     */
    public static void clearBinding(ItemStack totem) {
        if (totem == null || totem.getType() != Material.TOTEM_OF_UNDYING) {
            return;
        }

        ItemMeta meta = totem.getItemMeta();
        if (meta == null) return;

        PersistentDataContainer pdc = meta.getPersistentDataContainer();

        boolean infoShown = pdc.has(TOTEM_INFO_SHOWN_KEY, PersistentDataType.BYTE);

        pdc.remove(TOTEM_X_KEY);
        pdc.remove(TOTEM_Y_KEY);
        pdc.remove(TOTEM_Z_KEY);
        pdc.remove(TOTEM_WORLD_KEY);
        pdc.remove(TOTEM_YAW_KEY);
        pdc.remove(TOTEM_PITCH_KEY);
        pdc.remove(TOTEM_OWNER_KEY);
        pdc.remove(TOTEM_INFO_SHOWN_KEY);

        if (infoShown) {
            // Remove the lore/glint we added when binding
            meta.setLore(null);
            meta.setEnchantmentGlintOverride(null);
        }

        totem.setItemMeta(meta);
    }

    /**
     * Get the owner of a bound totem.
     *
     * @param totem The totem to check
     * @return The UUID of the owner, or null if no owner is set
     */
    public static UUID getTotemOwner(ItemStack totem) {
        if (totem == null || totem.getType() != Material.TOTEM_OF_UNDYING) {
            return null;
        }

        ItemMeta meta = totem.getItemMeta();
        if (meta == null) return null;

        PersistentDataContainer pdc = meta.getPersistentDataContainer();
        String ownerStr = pdc.get(TOTEM_OWNER_KEY, PersistentDataType.STRING);

        if (ownerStr == null) return null;

        try {
            return UUID.fromString(ownerStr);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    /**
     * Check whether a player owns a bound totem. Unlike legacy pearl rods, a
     * bound totem without an owner never works: the chamber only triggers for
     * the exact player who bound that physical totem.
     *
     * @param totem The totem to check
     * @param playerUUID The UUID of the player
     * @return true if the player is the owner of this bound totem
     */
    public static boolean isTotemOwner(ItemStack totem, UUID playerUUID) {
        UUID owner = getTotemOwner(totem);
        return owner != null && owner.equals(playerUUID);
    }

    /**
     * If the totem is bound to somebody else, strip the binding so giving the
     * totem away removes its chamber ability.
     *
     * @param totem The totem to check
     * @param playerUUID The UUID of the player who now holds the totem
     * @return true if a binding was removed
     */
    public static boolean clearBindingIfNotOwner(ItemStack totem, UUID playerUUID) {
        if (hasBoundTotem(totem) && !isTotemOwner(totem, playerUUID)) {
            clearBinding(totem);
            return true;
        }
        return false;
    }
}
