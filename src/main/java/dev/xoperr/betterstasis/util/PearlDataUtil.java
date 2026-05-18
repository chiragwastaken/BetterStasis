package dev.xoperr.betterstasis.util;

import dev.xoperr.betterstasis.BetterStasisPlugin;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.List;

/**
 * Utility class for managing pearl location data in fishing rods using PersistentDataContainer.
 */
public class PearlDataUtil {

    // PDC keys for storing pearl location in fishing rod
    private static final NamespacedKey PEARL_X_KEY =
        new NamespacedKey(BetterStasisPlugin.getInstance(), "pearl_x");
    private static final NamespacedKey PEARL_Y_KEY =
        new NamespacedKey(BetterStasisPlugin.getInstance(), "pearl_y");
    private static final NamespacedKey PEARL_Z_KEY =
        new NamespacedKey(BetterStasisPlugin.getInstance(), "pearl_z");
    private static final NamespacedKey PEARL_WORLD_KEY =
        new NamespacedKey(BetterStasisPlugin.getInstance(), "pearl_world");
    private static final NamespacedKey PEARL_YAW_KEY =
        new NamespacedKey(BetterStasisPlugin.getInstance(), "pearl_yaw");
    private static final NamespacedKey PEARL_PITCH_KEY =
        new NamespacedKey(BetterStasisPlugin.getInstance(), "pearl_pitch");

    /**
     * Bind a pearl location to a fishing rod item.
     *
     * @param rod The fishing rod to bind the location to
     * @param location The location to bind
     */
    public static void bindPearlLocation(ItemStack rod, Location location) {
        if (rod == null || rod.getType() != Material.FISHING_ROD) {
            return;
        }

        ItemMeta meta = rod.getItemMeta();
        if (meta == null) return;

        PersistentDataContainer pdc = meta.getPersistentDataContainer();

        // Store location data in PDC
        pdc.set(PEARL_X_KEY, PersistentDataType.DOUBLE, location.getX());
        pdc.set(PEARL_Y_KEY, PersistentDataType.DOUBLE, location.getY());
        pdc.set(PEARL_Z_KEY, PersistentDataType.DOUBLE, location.getZ());
        pdc.set(PEARL_WORLD_KEY, PersistentDataType.STRING,
                location.getWorld().getName());
        pdc.set(PEARL_YAW_KEY, PersistentDataType.FLOAT, location.getYaw());
        pdc.set(PEARL_PITCH_KEY, PersistentDataType.FLOAT, location.getPitch());

        // Check if rod information should be displayed
        boolean showInfo = BetterStasisPlugin.getInstance()
            .getConfig().getBoolean("settings.rod-appearance.show-information", true);

        if (showInfo) {
            // Update lore to show it's bound
            List<String> lore = new ArrayList<>();
            lore.add(ChatColor.LIGHT_PURPLE + "Bound Pearl");
            lore.add(ChatColor.GRAY + String.format("X: %.1f Y: %.1f Z: %.1f",
                location.getX(), location.getY(), location.getZ()));
            meta.setLore(lore);

            // Add enchantment glint for visual indicator
            meta.addEnchant(Enchantment.LUCK_OF_THE_SEA, 1, true);
            meta.addItemFlags(ItemFlag.HIDE_ENCHANTS);
        }

        rod.setItemMeta(meta);
    }

    /**
     * Check if a fishing rod has a bound pearl.
     *
     * @param rod The fishing rod to check
     * @return true if the rod has a bound pearl, false otherwise
     */
    public static boolean hasBoundPearl(ItemStack rod) {
        if (rod == null || rod.getType() != Material.FISHING_ROD) {
            return false;
        }

        ItemMeta meta = rod.getItemMeta();
        if (meta == null) return false;

        PersistentDataContainer pdc = meta.getPersistentDataContainer();
        return pdc.has(PEARL_X_KEY, PersistentDataType.DOUBLE);
    }

    /**
     * Retrieve the bound pearl location from a fishing rod.
     *
     * @param rod The fishing rod to retrieve the location from
     * @return The bound location, or null if no binding exists or world doesn't exist
     */
    public static Location getBoundLocation(ItemStack rod) {
        if (!hasBoundPearl(rod)) return null;

        ItemMeta meta = rod.getItemMeta();
        if (meta == null) return null;

        PersistentDataContainer pdc = meta.getPersistentDataContainer();

        String worldName = pdc.get(PEARL_WORLD_KEY, PersistentDataType.STRING);
        World world = Bukkit.getWorld(worldName);

        if (world == null) return null; // World no longer exists

        double x = pdc.get(PEARL_X_KEY, PersistentDataType.DOUBLE);
        double y = pdc.get(PEARL_Y_KEY, PersistentDataType.DOUBLE);
        double z = pdc.get(PEARL_Z_KEY, PersistentDataType.DOUBLE);
        float yaw = pdc.get(PEARL_YAW_KEY, PersistentDataType.FLOAT);
        float pitch = pdc.get(PEARL_PITCH_KEY, PersistentDataType.FLOAT);

        return new Location(world, x, y, z, yaw, pitch);
    }

    /**
     * Clear the binding from a fishing rod.
     *
     * @param rod The fishing rod to clear the binding from
     */
    public static void clearBinding(ItemStack rod) {
        if (rod == null || rod.getType() != Material.FISHING_ROD) {
            return;
        }

        ItemMeta meta = rod.getItemMeta();
        if (meta == null) return;

        PersistentDataContainer pdc = meta.getPersistentDataContainer();

        // Remove all pearl data from PDC
        pdc.remove(PEARL_X_KEY);
        pdc.remove(PEARL_Y_KEY);
        pdc.remove(PEARL_Z_KEY);
        pdc.remove(PEARL_WORLD_KEY);
        pdc.remove(PEARL_YAW_KEY);
        pdc.remove(PEARL_PITCH_KEY);

        // Check if rod information was displayed and should be removed
        boolean showInfo = BetterStasisPlugin.getInstance()
            .getConfig().getBoolean("settings.rod-appearance.show-information", true);

        if (showInfo) {
            // Remove lore and enchantment glint
            meta.setLore(null);
            meta.removeEnchant(Enchantment.LUCK_OF_THE_SEA);
            meta.removeItemFlags(ItemFlag.HIDE_ENCHANTS);
        }

        rod.setItemMeta(meta);
    }
}
