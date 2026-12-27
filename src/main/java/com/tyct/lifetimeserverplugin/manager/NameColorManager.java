package com.tyct.lifetimeserverplugin.manager;

import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scoreboard.Team;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

public final class NameColorManager {
    public static final String DEFAULT_KEY = "white";
    private static final String CONFIG_PATH = "name-colors";
    private static final String TEAM_PREFIX = "lts_pc_";
    private static final int TEAM_SUFFIX_LENGTH = 8;

    public record ColorOption(String key, NamedTextColor color, String code) {
    }

    private static final Map<String, NamedTextColor> NAMED_COLORS = new HashMap<>();

    static {
        NAMED_COLORS.put("BLACK", NamedTextColor.BLACK);
        NAMED_COLORS.put("DARK_BLUE", NamedTextColor.DARK_BLUE);
        NAMED_COLORS.put("DARK_GREEN", NamedTextColor.DARK_GREEN);
        NAMED_COLORS.put("DARK_AQUA", NamedTextColor.DARK_AQUA);
        NAMED_COLORS.put("DARK_RED", NamedTextColor.DARK_RED);
        NAMED_COLORS.put("DARK_PURPLE", NamedTextColor.DARK_PURPLE);
        NAMED_COLORS.put("GOLD", NamedTextColor.GOLD);
        NAMED_COLORS.put("GRAY", NamedTextColor.GRAY);
        NAMED_COLORS.put("DARK_GRAY", NamedTextColor.DARK_GRAY);
        NAMED_COLORS.put("BLUE", NamedTextColor.BLUE);
        NAMED_COLORS.put("GREEN", NamedTextColor.GREEN);
        NAMED_COLORS.put("AQUA", NamedTextColor.AQUA);
        NAMED_COLORS.put("RED", NamedTextColor.RED);
        NAMED_COLORS.put("LIGHT_PURPLE", NamedTextColor.LIGHT_PURPLE);
        NAMED_COLORS.put("YELLOW", NamedTextColor.YELLOW);
        NAMED_COLORS.put("WHITE", NamedTextColor.WHITE);
    }

    private final JavaPlugin plugin;
    private final Map<UUID, String> colors = new HashMap<>();
    private Consumer<Player> refreshTab = player -> {
    };

    public NameColorManager(JavaPlugin plugin) {
        this.plugin = plugin;
        reloadConfiguration();
    }

    public void setTabRefresher(Consumer<Player> refreshTab) {
        this.refreshTab = refreshTab == null ? player -> {
        } : refreshTab;
    }

    public static List<String> keys() {
        return NameColors.keys();
    }

    public static ColorOption parseColor(String input) {
        NameColors.Spec spec = NameColors.parse(input);
        if (spec == null) {
            return null;
        }
        return new ColorOption(spec.key(), NAMED_COLORS.get(spec.namedColor()), spec.code());
    }

    public ColorOption getOption(UUID uuid) {
        NameColors.Spec spec = NameColors.parse(colors.getOrDefault(uuid, DEFAULT_KEY));
        if (spec == null) {
            spec = NameColors.parse(DEFAULT_KEY);
        }
        return new ColorOption(spec.key(), NAMED_COLORS.get(spec.namedColor()), spec.code());
    }

    public String getColorKey(UUID uuid) {
        return colors.getOrDefault(uuid, DEFAULT_KEY);
    }

    public String getColorCode(UUID uuid) {
        return getOption(uuid).code();
    }

    public boolean setColor(Player player, String key) {
        return setColor(player.getUniqueId(), key);
    }

    public boolean setColor(UUID uuid, String key) {
        ColorOption option = parseColor(key);
        if (option == null) {
            return false;
        }
        colors.put(uuid, option.key());
        save();
        Player player = Bukkit.getPlayer(uuid);
        if (player != null && player.isOnline()) {
            applyTeam(player);
            refreshTab.accept(player);
        }
        return true;
    }

    public boolean resetColor(Player player) {
        return resetColor(player.getUniqueId());
    }

    public boolean resetColor(UUID uuid) {
        if (colors.remove(uuid) == null) {
            return false;
        }
        save();
        Player player = Bukkit.getPlayer(uuid);
        if (player != null && player.isOnline()) {
            applyTeam(player);
            refreshTab.accept(player);
        }
        return true;
    }

    public void applyTeam(Player player) {
        Scoreboard scoreboard = Bukkit.getScoreboardManager().getMainScoreboard();
        Team team = scoreboard.getTeam(teamName(player.getUniqueId()));
        if (team == null) {
            team = scoreboard.registerNewTeam(teamName(player.getUniqueId()));
        }
        Team current = scoreboard.getPlayerTeam(player);
        if (current != null && current != team && current.hasPlayer(player)) {
            current.removePlayer(player);
        }
        team.color(getOption(player.getUniqueId()).color());
        if (!team.hasPlayer(player)) {
            team.addPlayer(player);
        }
    }

    public void onJoin(Player player) {
        UUID uuid = player.getUniqueId();
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            if (player.isOnline()) {
                colors.putIfAbsent(uuid, DEFAULT_KEY);
                applyTeam(player);
                refreshTab.accept(player);
            }
        }, 5L);
    }

    public void refreshOnline() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            colors.putIfAbsent(player.getUniqueId(), DEFAULT_KEY);
            applyTeam(player);
            refreshTab.accept(player);
        }
    }

    public void reloadConfiguration() {
        colors.clear();
        ConfigurationSection section = plugin.getConfig().getConfigurationSection(CONFIG_PATH);
        if (section == null) {
            return;
        }
        for (String key : section.getKeys(false)) {
            try {
                UUID uuid = UUID.fromString(key);
                String value = section.getString(key);
                if (value != null && parseColor(value) != null) {
                    colors.put(uuid, value.trim().toLowerCase(Locale.ROOT));
                }
            } catch (IllegalArgumentException exception) {
                plugin.getLogger().warning("Ignoring invalid name color UUID: " + key);
            }
        }
    }

    private void save() {
        plugin.getConfig().set(CONFIG_PATH, null);
        ConfigurationSection section = plugin.getConfig().createSection(CONFIG_PATH);
        colors.forEach((uuid, color) -> section.set(uuid.toString(), color));
        plugin.saveConfig();
    }

    private static String teamName(UUID uuid) {
        String hex = uuid.toString().replace("-", "").substring(0, TEAM_SUFFIX_LENGTH);
        return TEAM_PREFIX + hex;
    }
}