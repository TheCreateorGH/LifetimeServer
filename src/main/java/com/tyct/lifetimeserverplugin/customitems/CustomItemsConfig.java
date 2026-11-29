package com.tyct.lifetimeserverplugin.customitems;

import java.io.File;
import java.io.IOException;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Level;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

public final class CustomItemsConfig {
    private final JavaPlugin plugin;
    private final File file;
    private FileConfiguration config;

    public CustomItemsConfig(JavaPlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "custom-items.yml");
        reload();
    }

    public void reload() {
        if (!file.exists()) {
            plugin.saveResource("custom-items.yml", false);
        }
        config = YamlConfiguration.loadConfiguration(file);
    }

    public int magnetRange() {
        return Math.clamp(config.getInt("magnet.range", 8), 2, 32);
    }

    public int stormbreakerCooldownSeconds() {
        return Math.max(1, config.getInt("stormbreaker.cooldown-seconds", 8));
    }

    public int stormbreakerBlastRadius() {
        return Math.max(1, config.getInt("stormbreaker.blast-radius", 5));
    }

    public int stormbreakerBlastDamage() {
        return Math.max(1, config.getInt("stormbreaker.blast-damage", 14));
    }

    public int sniperCooldownSeconds() {
        return Math.max(1, config.getInt("almost-sniper.cooldown-seconds", 1));
    }

    public double sniperProjectileSpeed() {
        return Math.max(0.1, config.getDouble("almost-sniper.projectile-speed", 3.0));
    }

    public double sniperDamagePerBlock() {
        return Math.max(0.0, config.getDouble("almost-sniper.damage-per-block", 0.25));
    }

    public int harvestAreaRadius() {
        return Math.max(1, config.getInt("harvest-hoe.area-radius", 3));
    }

    public int waystoneCooldownSeconds() {
        return Math.max(1, config.getInt("waystone.cooldown-seconds", 30));
    }

    public int waystoneMaxRange() {
        return Math.max(1, config.getInt("waystone.max-range", 500));
    }

    public int waystoneBlocksPerXp() {
        return Math.max(1, config.getInt("waystone.blocks-per-xp", 25));
    }

    public int waystoneMinimumXp() {
        return Math.max(0, config.getInt("waystone.minimum-xp", 5));
    }

    public int waystoneMaximumXp() {
        return Math.max(waystoneMinimumXp(), config.getInt("waystone.maximum-xp", 40));
    }

    public int waystoneCrossDimensionFee() {
        return Math.max(0, config.getInt("waystone.cross-dimension-fee", 10));
    }

    public boolean waystoneCrossDimensionEnabled() {
        return config.getBoolean("waystone.cross-dimension-enabled", true);
    }

    public Location waypoint(UUID id) {
        String path = "waypoints." + id;
        String worldName = config.getString(path + ".world");
        if (worldName == null) {
            return null;
        }
        World world = plugin.getServer().getWorld(worldName);
        if (world == null) {
            return null;
        }
        return new Location(world,
                config.getInt(path + ".x"),
                config.getInt(path + ".y"),
                config.getInt(path + ".z"));
    }

    public void setWaypoint(UUID id, Location location) {
        String path = "waypoints." + id;
        config.set(path + ".world", location.getWorld().getName());
        config.set(path + ".x", location.getBlockX());
        config.set(path + ".y", location.getBlockY());
        config.set(path + ".z", location.getBlockZ());
        save();
    }

    public void removeWaypoint(UUID id) {
        config.set("waypoints." + id, null);
        save();
    }

    public Set<UUID> waypointIds() {
        ConfigurationSection section = config.getConfigurationSection("waypoints");
        if (section == null) {
            return Set.of();
        }
        java.util.LinkedHashSet<UUID> ids = new java.util.LinkedHashSet<>();
        for (String key : section.getKeys(false)) {
            try {
                ids.add(UUID.fromString(key));
            } catch (IllegalArgumentException ignored) {
                // Ignore malformed legacy entries.
            }
        }
        return ids;
    }

    public Map<String, Object> valuesSnapshot() {
        return Map.of(
                "magnetRange", magnetRange(),
                "stormbreakerCooldown", stormbreakerCooldownSeconds(),
                "waystoneMaxRange", waystoneMaxRange());
    }

    public void save() {
        try {
            if (!file.getParentFile().exists() && !file.getParentFile().mkdirs()) {
                plugin.getLogger().warning("[CustomItems] Could not create plugin data folder.");
                return;
            }
            config.save(file);
        } catch (IOException exception) {
            plugin.getLogger().log(Level.SEVERE, "[CustomItems] Could not save custom-items.yml.", exception);
        }
    }
}
