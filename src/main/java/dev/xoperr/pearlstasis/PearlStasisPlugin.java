package dev.xoperr.pearlstasis;

import dev.xoperr.pearlstasis.listener.PlayerInteractListener;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * Main plugin class for Pearl Stasis Chamber system.
 * Allows players to bind ender pearls to fishing rods for later teleportation.
 */
public class PearlStasisPlugin extends JavaPlugin {

    private static PearlStasisPlugin instance;

    @Override
    public void onEnable() {
        instance = this;

        // Save default configuration
        saveDefaultConfig();

        // Register event listeners
        getServer().getPluginManager().registerEvents(
            new PlayerInteractListener(this), this
        );

        getLogger().info("Pearl Stasis plugin enabled!");
    }

    @Override
    public void onDisable() {
        getLogger().info("Pearl Stasis plugin disabled!");
    }

    /**
     * Get the plugin instance.
     *
     * @return The plugin instance
     */
    public static PearlStasisPlugin getInstance() {
        return instance;
    }
}
