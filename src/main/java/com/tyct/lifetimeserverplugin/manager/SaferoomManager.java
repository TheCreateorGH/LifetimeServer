package com.tyct.lifetimeserverplugin.manager;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import org.bukkit.plugin.java.JavaPlugin;

public final class SaferoomManager {
    private static final String CONFIG_PATH = "saferoom.allowed-names";

    private final JavaPlugin plugin;
    private final Set<String> allowedNames = new LinkedHashSet<>();

    public SaferoomManager(JavaPlugin plugin) {
        this.plugin = plugin;
        reload();
    }

    public boolean isAllowed(String name) {
        return allowedNames.stream().anyMatch(allowed -> allowed.equalsIgnoreCase(name));
    }

    public boolean add(String name) {
        if (isAllowed(name)) {
            return false;
        }
        allowedNames.add(name);
        save();
        return true;
    }

    public boolean remove(String name) {
        String storedName = allowedNames.stream()
                .filter(allowed -> allowed.equalsIgnoreCase(name))
                .findFirst()
                .orElse(null);
        if (storedName == null) {
            return false;
        }
        allowedNames.remove(storedName);
        save();
        return true;
    }

    public Collection<String> names() {
        return List.copyOf(allowedNames);
    }

    public void reload() {
        allowedNames.clear();
        for (String name : plugin.getConfig().getStringList(CONFIG_PATH)) {
            if (name != null && !name.isBlank() && !isAllowed(name)) {
                allowedNames.add(name);
            }
        }
    }

    private void save() {
        plugin.getConfig().set(CONFIG_PATH, allowedNames.stream().toList());
        plugin.saveConfig();
    }
}
