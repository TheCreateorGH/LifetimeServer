package com.tyct.lifetimeserverplugin.manager;

import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.UUID;

public final class ScaleManager {
    private final JavaPlugin plugin;

    public ScaleManager(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    public double getScale(UUID uuid) {
        return plugin.getConfig().getDouble(path(uuid), 1.0);
    }

    public void setScale(Player player, double scale) {
        applyScale(player, scale);
        plugin.getConfig().set(path(player.getUniqueId()), scale);
        plugin.saveConfig();
    }

    public void restoreScale(Player player) {
        if (plugin.getConfig().contains(path(player.getUniqueId()))) {
            applyScale(player, getScale(player.getUniqueId()));
        }
    }

    private void applyScale(Player player, double scale) {
        setBaseValue(player, Attribute.SCALE, scale);
        setBaseValue(player, Attribute.MOVEMENT_SPEED, 0.1 * scale);
        setBaseValue(player, Attribute.JUMP_STRENGTH, 0.42 * scale);
        setBaseValue(player, Attribute.GRAVITY, 0.08 * scale);
        setBaseValue(player, Attribute.STEP_HEIGHT, 0.6 * scale);
        setBaseValue(player, Attribute.SAFE_FALL_DISTANCE, 3.0 * scale);
        setBaseValue(player, Attribute.FALL_DAMAGE_MULTIPLIER, 1.0 / scale);
    }

    private void setBaseValue(Player player, Attribute attribute, double value) {
        AttributeInstance instance = player.getAttribute(attribute);
        if (instance != null) {
            instance.setBaseValue(value);
        }
    }

    private String path(UUID uuid) {
        return "scale." + uuid;
    }
}
