package dev.xoperr.betterstasis;

import dev.xoperr.betterstasis.command.PearlShareCommand;
import dev.xoperr.betterstasis.command.PearlToggleCommand;
import dev.xoperr.betterstasis.handler.EconomyHandler;
import dev.xoperr.betterstasis.listener.PlayerInteractListener;
import dev.xoperr.betterstasis.listener.TotemChamberListener;
import dev.xoperr.betterstasis.util.AllowedPlayersUtil;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * Main plugin class for Better Stasis Chamber system.
 * Allows players to bind ender pearls to fishing rods for later teleportation,
 * and totems to totem chambers so a popped totem teleports its owner there.
 * Stasis use is restricted to the usernames in allowed-players.json
 * (by default only "chiraggamer").
 */
public class BetterStasisPlugin extends JavaPlugin {

    private static BetterStasisPlugin instance;

    @Override
    public void onEnable() {
        instance = this;

        // Save default configuration
        saveDefaultConfig();

        // Load the username allowlist (allowed-players.json in the plugin folder)
        AllowedPlayersUtil.init();

        // Setup economy integration
        EconomyHandler.setupEconomy();

        // Register event listeners
        getServer().getPluginManager().registerEvents(
            new PlayerInteractListener(this), this
        );
        getServer().getPluginManager().registerEvents(
            new TotemChamberListener(this), this
        );

        // Register commands
        PearlShareCommand shareCommand = new PearlShareCommand();
        getCommand("pearlshare").setExecutor(shareCommand);
        getCommand("pearlshare").setTabCompleter(shareCommand);
        getCommand("pearlunshare").setExecutor(shareCommand);
        getCommand("pearlunshare").setTabCompleter(shareCommand);
        getCommand("pearlshared").setExecutor(shareCommand);
        getCommand("pearlshared").setTabCompleter(shareCommand);
        getCommand("pearltoggle").setExecutor(new PearlToggleCommand());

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
