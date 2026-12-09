package dev.xoperr.betterstasis.util;

import dev.xoperr.betterstasis.BetterStasisPlugin;
import org.bukkit.Sound;
import org.bukkit.entity.Player;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Username allowlist for the stasis features (pearl chambers and totem
 * chambers).
 *
 * <p>The authoritative list lives in
 * {@code plugins/BetterStasis/allowed-players.json} so the server owner can
 * add or remove player names there:</p>
 *
 * <pre>
 * {
 *   "allowedPlayers": [
 *     "chiraggamer"
 *   ]
 * }
 * </pre>
 *
 * <p>When the file is first created it is seeded from
 * {@code settings.allowed-players} in config.yml (default: {@code chiraggamer}).
 * After that the JSON file wins. The file is re-read automatically whenever
 * it changes on disk, so edits take effect without a restart.</p>
 *
 * <p>Matching is by username, case-insensitive. The check is fail-closed:
 * a missing/unreadable list allows nobody (unless the whole feature is
 * switched off with {@code settings.allowed-players-enabled: false}).</p>
 */
public class AllowedPlayersUtil {

    private static final String FILE_NAME = "allowed-players.json";
    private static final List<String> DEFAULT_PLAYERS = List.of("chiraggamer");
    private static final Pattern USERNAME_PATTERN = Pattern.compile("[A-Za-z0-9_]{3,16}");
    private static final Pattern QUOTED_PATTERN = Pattern.compile("\"([^\"]*)\"");

    private static Set<String> allowedLowercase = new LinkedHashSet<>();
    private static List<String> allowedUsernames = new ArrayList<>();
    private static long lastLoadedModified = -1L;
    private static boolean loaded = false;

    /**
     * Load (or create) the allowlist file. Called once on plugin enable.
     */
    public static synchronized void init() {
        File file = getFile();
        try {
            if (!file.exists()) {
                List<String> seed = seedUsernames();
                writeFile(file, seed);
                BetterStasisPlugin.getInstance().getLogger().info(
                    "Created " + FILE_NAME + " with allowed players: " + seed
                        + " (edit this file to add/remove players)");
            }
        } catch (IOException e) {
            BetterStasisPlugin.getInstance().getLogger().warning(
                "Could not create " + FILE_NAME + ": " + e.getMessage());
        }
        reload(true);
    }

    /**
     * Check whether a player may use the stasis features.
     *
     * @param player The player to check
     * @return true if allowed (or the allowlist is disabled in config)
     */
    public static boolean isAllowed(Player player) {
        if (player == null) {
            return false;
        }
        return isAllowedUsername(player.getName());
    }

    /**
     * Check whether a username may use the stasis features.
     *
     * @param username The username to check (case-insensitive)
     * @return true if allowed (or the allowlist is disabled in config)
     */
    public static synchronized boolean isAllowedUsername(String username) {
        if (!isAllowlistEnabled()) {
            return true;
        }
        if (username == null) {
            return false;
        }
        reloadIfChanged();
        return allowedLowercase.contains(username.toLowerCase(Locale.ROOT));
    }

    /**
     * Send the standard "not allowed" message to a player.
     *
     * @param player The player to notify
     */
    public static void sendDenied(Player player) {
        FeedbackUtil.sendMessage(player,
            "Stasis features are only available to allowed players. "
                + "Ask an admin to add \"" + player.getName()
                + "\" to allowed-players.json in the plugin folder.",
            FeedbackUtil.MessageType.ERROR);
        FeedbackUtil.playSound(player, Sound.ENTITY_ENDERMAN_TELEPORT, 0.5f, 0.5f);
    }

    /**
     * Get the currently loaded allowed usernames (original casing).
     */
    public static synchronized List<String> getAllowedUsernames() {
        if (isAllowlistEnabled()) {
            reloadIfChanged();
        }
        return Collections.unmodifiableList(new ArrayList<>(allowedUsernames));
    }

    /**
     * Get the allowlist file (plugins/BetterStasis/allowed-players.json).
     */
    public static File getFile() {
        return new File(BetterStasisPlugin.getInstance().getDataFolder(), FILE_NAME);
    }

    private static boolean isAllowlistEnabled() {
        return BetterStasisPlugin.getInstance().getConfig()
            .getBoolean("settings.allowed-players-enabled", true);
    }

    private static List<String> seedUsernames() {
        var config = BetterStasisPlugin.getInstance().getConfig();
        List<String> fromConfig = config.contains("settings.allowed-players")
            ? config.getStringList("settings.allowed-players")
            : null;

        List<String> seed = fromConfig != null ? fromConfig : DEFAULT_PLAYERS;
        List<String> valid = new ArrayList<>();
        for (String name : seed) {
            String trimmed = name == null ? null : name.trim();
            if (trimmed != null && USERNAME_PATTERN.matcher(trimmed).matches()) {
                valid.add(trimmed);
            }
        }
        return valid.isEmpty() ? new ArrayList<>(DEFAULT_PLAYERS) : valid;
    }

    private static synchronized void reloadIfChanged() {
        File file = getFile();
        long modified = file.exists() ? file.lastModified() : -1L;
        if (!loaded || modified != lastLoadedModified) {
            reload(false);
        }
    }

    private static synchronized void reload(boolean force) {
        File file = getFile();
        long modified = file.exists() ? file.lastModified() : -1L;
        if (!force && loaded && modified == lastLoadedModified) {
            return;
        }

        Set<String> lowercase = new LinkedHashSet<>();
        List<String> names = new ArrayList<>();

        try {
            if (file.exists()) {
                String text = Files.readString(file.toPath(), StandardCharsets.UTF_8);
                Matcher matcher = QUOTED_PATTERN.matcher(text);
                while (matcher.find()) {
                    String token = matcher.group(1).trim();
                    // Skip the JSON key itself; everything else must be a username
                    if (token.equals("allowedPlayers")) {
                        continue;
                    }
                    if (USERNAME_PATTERN.matcher(token).matches()) {
                        names.add(token);
                        lowercase.add(token.toLowerCase(Locale.ROOT));
                    } else if (!token.isEmpty()) {
                        BetterStasisPlugin.getInstance().getLogger().warning(
                            "Ignoring invalid player name '" + token + "' in " + FILE_NAME
                                + " (usernames are 3-16 letters, numbers or underscores)");
                    }
                }
            }
        } catch (IOException e) {
            BetterStasisPlugin.getInstance().getLogger().warning(
                "Could not read " + FILE_NAME + ": " + e.getMessage()
                    + " - treating the allowlist as empty (nobody allowed)");
            lowercase.clear();
            names.clear();
        }

        allowedLowercase = lowercase;
        allowedUsernames = names;
        lastLoadedModified = modified;
        loaded = true;

        BetterStasisPlugin.getInstance().getLogger().info(
            "BetterStasis allowed players (" + names.size() + "): "
                + (names.isEmpty() ? "(none)" : String.join(", ", names)));
    }

    private static void writeFile(File file, List<String> usernames) throws IOException {
        File parent = file.getParentFile();
        if (parent != null && !parent.exists()) {
            Files.createDirectories(parent.toPath());
        }

        StringBuilder json = new StringBuilder();
        json.append("{\n");
        json.append("  \"allowedPlayers\": [\n");
        for (int i = 0; i < usernames.size(); i++) {
            json.append("    \"").append(usernames.get(i)).append("\"");
            json.append(i < usernames.size() - 1 ? ",\n" : "\n");
        }
        json.append("  ]\n");
        json.append("}\n");

        Files.writeString(file.toPath(), json.toString(), StandardCharsets.UTF_8);
    }
}
