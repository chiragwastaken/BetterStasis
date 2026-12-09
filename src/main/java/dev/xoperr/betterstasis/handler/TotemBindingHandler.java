package dev.xoperr.betterstasis.handler;

import dev.xoperr.betterstasis.BetterStasisPlugin;
import dev.xoperr.betterstasis.util.AllowedPlayersUtil;
import dev.xoperr.betterstasis.util.FeedbackUtil;
import dev.xoperr.betterstasis.util.TotemDataUtil;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Vector;

/**
 * Handler for binding a Totem of Undying to a totem chamber: the totem
 * equivalent of {@link PearlBindingHandler}.
 *
 * <p>There is no thrown entity to find like an ender pearl, so the chamber
 * location is the block the player is looking at / clicked (stand 2-8 blocks
 * from the chamber and aim at it), falling back to the player's own location
 * when aiming at the sky.</p>
 */
public class TotemBindingHandler {

    /**
     * Handle the totem binding process (Shift + Right-Click with a totem).
     *
     * @param player The player binding the totem
     * @param totem The totem item in the player's hand
     * @param clickedBlock The block the player right-clicked, or null for air
     */
    public static void handleBinding(Player player, ItemStack totem, Block clickedBlock) {
        // Only allowed usernames may use stasis features (allowed-players.json)
        if (!AllowedPlayersUtil.isAllowed(player)) {
            AllowedPlayersUtil.sendDenied(player);
            return;
        }

        // Check if totem is already bound
        if (TotemDataUtil.hasBoundTotem(totem)) {
            FeedbackUtil.sendMessage(player,
                "This totem is already bound to a chamber! Drop it to unbind it, "
                    + "then bind it again at the new chamber.",
                FeedbackUtil.MessageType.ERROR);
            FeedbackUtil.playSound(player, Sound.ENTITY_ENDERMAN_TELEPORT, 0.5f, 0.5f);
            return;
        }

        if (!player.hasPermission("betterstasis.totem")) {
            FeedbackUtil.sendMessage(player,
                "You don't have permission to bind a totem chamber!",
                FeedbackUtil.MessageType.ERROR);
            FeedbackUtil.playSound(player, Sound.ENTITY_ENDERMAN_TELEPORT, 0.5f, 0.5f);
            return;
        }

        // Determine the chamber location before charging, so a failed bind is free
        double searchRadius = BetterStasisPlugin.getInstance()
            .getConfig().getDouble("settings.totem-chamber.search-radius", 8.0);
        Location playerLoc = player.getLocation();

        Block targetBlock = clickedBlock;
        if (targetBlock == null) {
            int radius = Math.max(1, (int) Math.ceil(searchRadius));
            targetBlock = player.getTargetBlockExact(radius);
        }

        Location chamberLocation;
        if (targetBlock != null && !targetBlock.getType().isAir()) {
            // Stand on top of the aimed-at chamber block, facing back toward the player
            chamberLocation = new Location(targetBlock.getWorld(),
                targetBlock.getX() + 0.5,
                targetBlock.getY() + 1.0,
                targetBlock.getZ() + 0.5);

            Vector direction = playerLoc.toVector().subtract(chamberLocation.toVector());
            direction.setY(0);
            if (direction.lengthSquared() > 0.01) {
                chamberLocation.setDirection(direction);
            }
        } else {
            // Aiming at the sky: bind the chamber here, where the player stands
            chamberLocation = playerLoc.clone();
        }

        // Charge for binding if economy is enabled
        if (EconomyHandler.isEconomyEnabled()) {
            if (!EconomyHandler.chargeTotemBinding(player)) {
                FeedbackUtil.playSound(player, Sound.ENTITY_ENDERMAN_TELEPORT, 0.5f, 0.5f);
                return;
            }
        }

        // Bind the chamber location (and the owner) to the physical totem
        TotemDataUtil.bindTotemLocation(totem, chamberLocation, player.getUniqueId());

        // Provide feedback
        FeedbackUtil.sendMessage(player,
            String.format("Totem bound to chamber at X: %.1f Y: %.1f Z: %.1f in %s!",
                chamberLocation.getX(), chamberLocation.getY(), chamberLocation.getZ(),
                chamberLocation.getWorld().getName()),
            FeedbackUtil.MessageType.SUCCESS);
        FeedbackUtil.sendMessage(player,
            "Keep this totem in your hand: if it pops, you will teleport to the chamber.",
            FeedbackUtil.MessageType.INFO);

        FeedbackUtil.playSound(player, Sound.BLOCK_ENCHANTMENT_TABLE_USE, 1.0f, 1.5f);
        FeedbackUtil.spawnParticles(chamberLocation, Particle.TOTEM_OF_UNDYING, 30);
        FeedbackUtil.spawnParticles(playerLoc, Particle.GLOW, 30);
    }
}
