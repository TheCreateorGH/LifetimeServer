package com.tyct.lifetimeserverplugin.manager;

import com.tyct.lifetimeserverplugin.LifetimeServer;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import org.bukkit.Material;

public final class NoSnowManager {
    private static final String CONFIG_PATH = "no-snow-blocks";

    private final LifetimeServer plugin;
    private final EnumSet<Material> blockedMaterials = EnumSet.noneOf(Material.class);

    public NoSnowManager(LifetimeServer plugin) {
        this.plugin = Objects.requireNonNull(plugin);
        load();
    }

    public boolean isBlocked(Material material) {
        return blockedMaterials.contains(material);
    }

    public boolean add(Material material) {
        Objects.requireNonNull(material);
        if (!material.isBlock() || material.isAir() || !blockedMaterials.add(material)) {
            return false;
        }
        save();
        return true;
    }

    public boolean remove(Material material) {
        Objects.requireNonNull(material);
        if (!blockedMaterials.remove(material)) {
            return false;
        }
        save();
        return true;
    }

    public Set<Material> getAll() {
        return Collections.unmodifiableSet(blockedMaterials);
    }

    public void reloadConfiguration() {
        load();
    }

    private void load() {
        blockedMaterials.clear();
        List<?> configured = plugin.getConfig().getList(CONFIG_PATH, List.of());
        for (Object entry : configured) {
            if (!(entry instanceof String name)) {
                plugin.getLogger().warning("Ignoring invalid no-snow-blocks entry: " + entry);
                continue;
            }
            Material material = Material.matchMaterial(name);
            if (material == null || !material.isBlock() || material.isAir()) {
                plugin.getLogger().warning("Ignoring unknown or invalid no-snow block: " + name);
                continue;
            }
            blockedMaterials.add(material);
        }
    }

    private void save() {
        List<String> names = blockedMaterials.stream()
                .map(Material::name)
                .sorted()
                .toList();
        plugin.getConfig().set(CONFIG_PATH, names);
        plugin.saveConfig();
    }
}
