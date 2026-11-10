package com.tyct.lifetimeserverplugin.manager.ChatArea;

import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.plugin.java.JavaPlugin;


public final class ChatAreaResolver {
    private final JavaPlugin plugin;
    private final Map<String, ChatArea> areas = new HashMap<>();

    public ChatAreaResolver(JavaPlugin plugin, ConfigurationSection section, String areaList) {
        this.plugin = plugin;
        load(section, areaList);
    }

    public ChatArea find(Location location) {
        return ChatAreaSelector.select(areas.values(), location.getWorld().getName(),
                location.getBlockX(), location.getBlockY(), location.getBlockZ());
    }

    public long matchingCount(Location location) {
        return ChatAreaSelector.count(areas.values(), location.getWorld().getName(),
                location.getBlockX(), location.getBlockY(), location.getBlockZ());
    }

    public ChatArea get(String id) {
        return areas.get(id);
    }

    public Collection<ChatArea> values() {
        return areas.values();
    }

    public Set<String> ids() {
        return Set.copyOf(areas.keySet());
    }

    private void load(ConfigurationSection section, String areaList) {
        if (section == null) {
            plugin.getLogger().warning("CustomChat has no configured areas section.");
            return;
        }

        Set<String> configuredAreas = Arrays.stream(areaList.split(","))
                .map(String::trim)
                .filter(value -> !value.isBlank())
                .collect(Collectors.toSet());

        for (String id : section.getKeys(false)) {
            if (!configuredAreas.isEmpty() && !configuredAreas.contains(id)) {
                continue;
            }
            ConfigurationSection area = section.getConfigurationSection(id);
            if (area == null) {
                plugin.getLogger().warning("CustomChat area is not a section: " + id);
                continue;
            }

            var pos1 = area.getIntegerList("pos1");
            var pos2 = area.getIntegerList("pos2");
            String world = area.getString("world", "");
            if (pos1.size() < 3 || pos2.size() < 3 || world.isBlank()) {
                plugin.getLogger().warning("Skipping invalid CustomChat area: " + id);
                continue;
            }
            if (Bukkit.getWorld(world) == null) {
                plugin.getLogger().warning("CustomChat area " + id
                        + " references a world that is not loaded: " + world);
            }

            areas.put(id, new ChatArea(
                    id,
                    area.getString("display", id),
                    world,
                    Math.min(pos1.get(0), pos2.get(0)),
                    Math.max(pos1.get(0), pos2.get(0)),
                    Math.min(pos1.get(1), pos2.get(1)),
                    Math.max(pos1.get(1), pos2.get(1)),
                    Math.min(pos1.get(2), pos2.get(2)),
                    Math.max(pos1.get(2), pos2.get(2)),
                    area.getInt("priority", 0),
                    area.getBoolean("enabled", true)));
        }
    }
}
