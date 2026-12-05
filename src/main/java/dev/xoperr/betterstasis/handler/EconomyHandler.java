package dev.xoperr.betterstasis.handler;

import dev.xoperr.betterstasis.BetterStasisPlugin;
import dev.xoperr.betterstasis.util.FeedbackUtil;
import net.milkbowl.vault.economy.Economy;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.plugin.RegisteredServiceProvider;

/**
 * Handler for managing all Vault economy operations.
 */
public class EconomyHandler {

    private static Economy economy = null;
    private static boolean economyEnabled = false;

    /**
     * Setup economy integration with Vault.
     * Logs warning if Vault is not found.
     */
    public static void setupEconomy() {
        if (BetterStasisPlugin.getInstance().getServer().getPluginManager().getPlugin("Vault") == null) {
            BetterStasisPlugin.getInstance().getLogger().warning(
                "Vault not found! Economy features will be disabled."
            );
            economyEnabled = false;
            return;
        }

        RegisteredServiceProvider<Economy> rsp = BetterStasisPlugin.getInstance()
            .getServer().getServicesManager().getRegistration(Economy.class);

        if (rsp == null) {
            BetterStasisPlugin.getInstance().getLogger().warning(
                "No economy plugin found! Economy features will be disabled."
            );
            economyEnabled = false;
            return;
        }

        economy = rsp.getProvider();

        // Check if economy is enabled in config
        economyEnabled = BetterStasisPlugin.getInstance()
            .getConfig().getBoolean("economy.enabled", false);

        if (economyEnabled) {
            BetterStasisPlugin.getInstance().getLogger().info(
                "Economy integration enabled with " + economy.getName()
            );
        } else {
            BetterStasisPlugin.getInstance().getLogger().info(
                "Economy integration available but disabled in config"
            );
        }
    }

    /**
     * Check if economy is enabled and available.
     *
     * @return true if economy is active, false otherwise
     */
    public static boolean isEconomyEnabled() {
        return economyEnabled && economy != null;
    }

    /**
     * Calculate the cost of a teleport based on distance.
     *
     * @param from Starting location
     * @param to Destination location
     * @return The calculated cost
     */
    public static double calculateTeleportCost(Location from, Location to) {
        if (!isEconomyEnabled()) {
            return 0.0;
        }

        double baseCost = BetterStasisPlugin.getInstance()
            .getConfig().getDouble("economy.teleport.base-cost", 10.0);
        double costPerBlock = BetterStasisPlugin.getInstance()
            .getConfig().getDouble("economy.teleport.cost-per-block", 0.5);
        double maxCost = BetterStasisPlugin.getInstance()
            .getConfig().getDouble("economy.teleport.max-cost", 1000.0);

        // Different worlds = use max cost
        if (!from.getWorld().equals(to.getWorld())) {
            return Math.min(baseCost * 10, maxCost);
        }

        double distance = from.distance(to);
        double totalCost = baseCost + (distance * costPerBlock);

        return Math.min(totalCost, maxCost);
    }

    /**
     * Charge a player for teleporting.
     *
     * @param player The player to charge
     * @param from Starting location
     * @param to Destination location
     * @return true if successfully charged, false if insufficient funds
     */
    public static boolean chargeTeleport(Player player, Location from, Location to) {
        if (!isEconomyEnabled()) {
            return true;
        }

        double cost = calculateTeleportCost(from, to);

        if (!economy.has(player, cost)) {
            FeedbackUtil.sendMessage(player,
                String.format("Insufficient funds! Need %s%.2f",
                    economy.currencyNamePlural(), cost),
                FeedbackUtil.MessageType.ERROR);
            return false;
        }

        economy.withdrawPlayer(player, cost);

        FeedbackUtil.sendMessage(player,
            String.format("Charged %s%.2f for teleport",
                economy.currencyNamePlural(), cost),
            FeedbackUtil.MessageType.INFO);

        return true;
    }

    /**
     * Refund a player for a failed teleport.
     *
     * @param player The player to refund
     * @param amount The amount to refund
     */
    public static void refundTeleport(Player player, double amount) {
        if (!isEconomyEnabled() || amount <= 0) {
            return;
        }

        economy.depositPlayer(player, amount);

        FeedbackUtil.sendMessage(player,
            String.format("Refunded %s%.2f due to failed teleport",
                economy.currencyNamePlural(), amount),
            FeedbackUtil.MessageType.INFO);
    }

    /**
     * Charge a player for binding a pearl.
     *
     * @param player The player to charge
     * @return true if successfully charged, false if insufficient funds
     */
    public static boolean chargeBinding(Player player) {
        if (!isEconomyEnabled()) {
            return true;
        }

        double cost = BetterStasisPlugin.getInstance()
            .getConfig().getDouble("economy.binding.cost", 5.0);

        if (!economy.has(player, cost)) {
            FeedbackUtil.sendMessage(player,
                String.format("Insufficient funds! Need %s%.2f to bind pearl",
                    economy.currencyNamePlural(), cost),
                FeedbackUtil.MessageType.ERROR);
            return false;
        }

        economy.withdrawPlayer(player, cost);

        FeedbackUtil.sendMessage(player,
            String.format("Charged %s%.2f for pearl binding",
                economy.currencyNamePlural(), cost),
            FeedbackUtil.MessageType.INFO);

        return true;
    }

    /**
     * Charge a player for binding a totem to a totem chamber.
     * Uses {@code economy.totem-binding.cost} when set, falling back to the
     * pearl {@code economy.binding.cost}.
     *
     * @param player The player binding the totem
     * @return true if successfully charged, false if insufficient funds
     */
    public static boolean chargeTotemBinding(Player player) {
        if (!isEconomyEnabled()) {
            return true;
        }

        var config = BetterStasisPlugin.getInstance().getConfig();
        double fallback = config.getDouble("economy.binding.cost", 5.0);
        double cost = config.getDouble("economy.totem-binding.cost", fallback);

        if (!economy.has(player, cost)) {
            FeedbackUtil.sendMessage(player,
                String.format("Insufficient funds! Need %s%.2f to bind totem",
                    economy.currencyNamePlural(), cost),
                FeedbackUtil.MessageType.ERROR);
            return false;
        }

        economy.withdrawPlayer(player, cost);

        FeedbackUtil.sendMessage(player,
            String.format("Charged %s%.2f for totem binding",
                economy.currencyNamePlural(), cost),
            FeedbackUtil.MessageType.INFO);

        return true;
    }
}
