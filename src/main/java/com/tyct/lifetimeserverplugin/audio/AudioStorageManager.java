package com.tyct.lifetimeserverplugin.audio;

import java.io.File;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Level;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

public final class AudioStorageManager {
    private final JavaPlugin plugin;
    private final File file;

    public AudioStorageManager(JavaPlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "audiosystems.yml");
    }

    public Map<String, AudioSystemModel> load(double defaultRange) {
        Map<String, AudioSystemModel> systems = new LinkedHashMap<>();
        if (!file.exists()) {
            return systems;
        }
        FileConfiguration config = YamlConfiguration.loadConfiguration(file);
        ConfigurationSection section = config.getConfigurationSection("systems");
        if (section == null) {
            return systems;
        }
        for (String id : section.getKeys(false)) {
            String path = "systems." + id;
            Location master = readLocation(config, path + ".master");
            if (master == null) {
                plugin.getLogger().warning("[AudioModule] Ignoring system '" + id
                        + "' because its master location is invalid.");
                continue;
            }
            AudioSystemModel model = new AudioSystemModel(
                    id,
                    master,
                    config.getDouble(path + ".range", defaultRange),
                    config.getDouble(path + ".volume", 1.0),
                    config.getBoolean(path + ".mute_jukebox", false));
            for (String speaker : config.getStringList(path + ".speakers")) {
                Location location = readLocationString(speaker);
                if (location != null) {
                    model.addSpeaker(location);
                }
            }
            model.valid(config.getBoolean(path + ".valid", true));
            systems.put(id.toLowerCase(java.util.Locale.ROOT), model);
        }
        return systems;
    }

    public void save(Map<String, AudioSystemModel> systems) {
        FileConfiguration config = new YamlConfiguration();
        for (AudioSystemModel model : systems.values()) {
            String path = "systems." + model.id();
            writeLocation(config, path + ".master", model.master());
            config.set(path + ".range", model.range());
            config.set(path + ".volume", model.volume());
            config.set(path + ".mute_jukebox", model.muteJukebox());
            config.set(path + ".valid", model.valid());
            config.set(path + ".speakers", model.speakers().stream()
                    .map(this::locationString)
                    .toList());
        }
        try {
            if (!file.getParentFile().exists() && !file.getParentFile().mkdirs()) {
                plugin.getLogger().warning("[AudioModule] Could not create plugin data folder.");
            }
            config.save(file);
        } catch (IOException exception) {
            plugin.getLogger().log(Level.SEVERE, "[AudioModule] Could not save audiosystems.yml.", exception);
        }
    }

    private Location readLocation(FileConfiguration config, String path) {
        String world = config.getString(path + ".world");
        if (world == null) {
            return null;
        }
        World loadedWorld = resolveWorld(world);
        return loadedWorld == null ? null : new Location(
                loadedWorld,
                config.getInt(path + ".x"),
                config.getInt(path + ".y"),
                config.getInt(path + ".z"));
    }

    private Location readLocationString(String value) {
        String[] parts = value.split(",", -1);
        if (parts.length != 4) {
            return null;
        }
        World world = resolveWorld(parts[0]);
        if (world == null) {
            return null;
        }
        try {
            return new Location(world, Integer.parseInt(parts[1]), Integer.parseInt(parts[2]),
                    Integer.parseInt(parts[3]));
        } catch (NumberFormatException exception) {
            return null;
        }
    }

    private World resolveWorld(String value) {
        try {
            World world = Bukkit.getWorld(UUID.fromString(value));
            return world != null ? world : Bukkit.getWorld(value);
        } catch (IllegalArgumentException ignored) {
            return Bukkit.getWorld(value);
        }
    }

    private void writeLocation(FileConfiguration config, String path, Location location) {
        config.set(path + ".world", worldId(location));
        config.set(path + ".x", location.getBlockX());
        config.set(path + ".y", location.getBlockY());
        config.set(path + ".z", location.getBlockZ());
    }

    private String locationString(Location location) {
        return worldId(location) + "," + location.getBlockX() + "," + location.getBlockY() + ","
                + location.getBlockZ();
    }

    private String worldId(Location location) {
        return AudioSystemModel.worldId(location);
    }
}
