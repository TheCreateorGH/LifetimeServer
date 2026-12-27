package com.tyct.lifetimeserverplugin.manager;

import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

public final class NicknameManager {
    public static final int MAX_LENGTH = NameRules.MAX_LENGTH;
    private static final String CONFIG_PATH = "nicknames";

    private final JavaPlugin plugin;
    private final Map<UUID, String> nicknames = new HashMap<>();
    private Consumer<Player> refreshTab = player -> {
    };

    public NicknameManager(JavaPlugin plugin) {
        this.plugin = plugin;
        reloadConfiguration();
    }

    public void setTabRefresher(Consumer<Player> refreshTab) {
        this.refreshTab = refreshTab == null ? player -> {
        } : refreshTab;
    }

    public static boolean isValidNickname(String nickname) {
        return NameRules.isValid(nickname);
    }

    public String getNickname(UUID uuid) {
        return nicknames.get(uuid);
    }

    public String getDisplayName(Player player) {
        String nickname = nicknames.get(player.getUniqueId());
        return nickname != null ? nickname : player.getName();
    }

    public boolean setNickname(Player player, String nickname) {
        return setNickname(player.getUniqueId(), nickname);
    }

    public boolean setNickname(UUID uuid, String nickname) {
        if (!isValidNickname(nickname)) {
            return false;
        }
        nicknames.put(uuid, nickname.trim());
        save();
        Player player = Bukkit.getPlayer(uuid);
        if (player != null && player.isOnline()) {
            apply(player);
            refreshTab.accept(player);
        }
        return true;
    }

    public boolean clearNickname(Player player) {
        return clearNickname(player.getUniqueId());
    }

    public boolean clearNickname(UUID uuid) {
        if (nicknames.remove(uuid) == null) {
            return false;
        }
        save();
        Player player = Bukkit.getPlayer(uuid);
        if (player != null && player.isOnline()) {
            apply(player);
            refreshTab.accept(player);
        }
        return true;
    }

    public void apply(Player player) {
        player.displayName(Component.text(getDisplayName(player)));
    }

    public void onJoin(Player player) {
        UUID uuid = player.getUniqueId();
        if (!nicknames.containsKey(uuid)) {
            return;
        }
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            if (player.isOnline()) {
                apply(player);
                refreshTab.accept(player);
            }
        }, 10L);
    }

    public void refreshOnline() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (nicknames.containsKey(player.getUniqueId())) {
                apply(player);
            }
            refreshTab.accept(player);
        }
    }

    public void reloadConfiguration() {
        nicknames.clear();
        ConfigurationSection section = plugin.getConfig().getConfigurationSection(CONFIG_PATH);
        if (section == null) {
            return;
        }
        for (String key : section.getKeys(false)) {
            try {
                UUID uuid = UUID.fromString(key);
                String value = section.getString(key);
                if (value != null && isValidNickname(value)) {
                    nicknames.put(uuid, value.trim());
                }
            } catch (IllegalArgumentException exception) {
                plugin.getLogger().warning("Ignoring invalid nickname UUID: " + key);
            }
        }
    }

    private void save() {
        plugin.getConfig().set(CONFIG_PATH, null);
        ConfigurationSection section = plugin.getConfig().createSection(CONFIG_PATH);
        nicknames.forEach((uuid, nickname) -> section.set(uuid.toString(), nickname));
        plugin.saveConfig();
    }
}