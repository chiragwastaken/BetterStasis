package dev.xoperr.betterstasis;

import dev.xoperr.betterstasis.listener.PlayerInteractListener;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * Main plugin class for Better Stasis Chamber system.
 * Allows players to bind ender pearls to fishing rods for later teleportation.
 */
public class BetterStasisPlugin extends JavaPlugin {

    private static BetterStasisPlugin instance;

    @Override
    public void onEnable() {
        instance = this;

        // Save default configuration
        saveDefaultConfig();

        // Register event listeners
        getServer().getPluginManager().registerEvents(
            new PlayerInteractListener(this), this
        );

        getLogger().info("Better Stasis plugin enabled!");
    }

    @Override
    public void onDisable() {
        getLogger().info("Better Stasis plugin disabled!");
    }

    /**
     * Get the plugin instance.
     *
     * @return The plugin instance
     */
    public static BetterStasisPlugin getInstance() {
        return instance;
    }
}
