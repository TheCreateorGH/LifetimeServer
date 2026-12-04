package com.tyct.lifetimeserverplugin.manager;

import com.tyct.lifetimeserverplugin.utils.ActionbarHandler;
import com.tyct.lifetimeserverplugin.utils.MessageSender;
import io.papermc.paper.event.player.AsyncChatEvent;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

public final class DndManager implements AutoCloseable {
    private static final int ACTIONBAR_PRIORITY = 20;
    private static final long WARNING_PERIOD_TICKS = 20L;
    private static final Duration WARNING_DURATION = Duration.ofSeconds(2);
    private static final long OLD_NOTICE_RETENTION_NANOS = Duration.ofMinutes(10).toNanos();
    private static final String CONFIG_PATH = "dnd.players.";

    private final JavaPlugin plugin;
    private final ActionbarHandler actionbarHandler;
    private final MessageSender messages = new MessageSender();
    private final Map<UUID, PlayerState> players = new HashMap<>();
    private final Map<NotificationKey, Long> lastChatWarnings = new HashMap<>();
    private final BukkitTask warningTask;

    private int warningDistance;
    private ArmorStand testEntity;
    private String testEntityName;

    public DndManager(JavaPlugin plugin, ActionbarHandler actionbarHandler) {
        this.plugin = plugin;
        this.actionbarHandler = actionbarHandler;
        reloadConfiguration();
        warningTask = Bukkit.getScheduler().runTaskTimer(
                plugin, this::showNearbyWarnings, WARNING_PERIOD_TICKS, WARNING_PERIOD_TICKS);
    }

    public void reloadConfiguration() {
        int configuredDistance = plugin.getConfig().getInt("dnd.warning-distance", 10);
        warningDistance = Math.max(1, Math.min(100, configuredDistance));
        if (configuredDistance != warningDistance) {
            plugin.getLogger().warning(
                    "DND warning distance must be between 1 and 100; using " + warningDistance + ".");
        }

        players.clear();
        ConfigurationSection section = plugin.getConfig().getConfigurationSection("dnd.players");
        if (section != null) {
            for (String key : section.getKeys(false)) {
                UUID playerId;
                try {
                    playerId = UUID.fromString(key);
                } catch (IllegalArgumentException exception) {
                    plugin.getLogger().warning("Ignoring invalid DND player UUID: " + key);
                    continue;
                }

                List<String> aliases = new ArrayList<>();
                for (String alias : plugin.getConfig().getStringList(CONFIG_PATH + key + ".aliases")) {
                    if (DndRules.validateAlias(alias, aliases) == DndRules.AliasValidation.VALID) {
                        aliases.add(alias.trim());
                    } else {
                        plugin.getLogger().warning(
                                "Ignoring invalid saved DND alias for player " + key + ".");
                    }
                }
                boolean enabled = plugin.getConfig().getBoolean(CONFIG_PATH + key + ".enabled", false);
                players.put(playerId, new PlayerState(enabled, List.copyOf(aliases)));
            }
        }
        reconcileVisibility();
    }

    public boolean isEnabled(UUID playerId) {
        return state(playerId).enabled();
    }

    public List<String> aliases(UUID playerId) {
        return state(playerId).aliases();
    }

    public void setEnabled(Player player, boolean enabled) {
        UUID playerId = player.getUniqueId();
        PlayerState current = state(playerId);
        players.put(playerId, new PlayerState(enabled, current.aliases()));
        save(playerId);
        reconcileVisibility();
    }

    public DndRules.AliasValidation addAlias(UUID playerId, String alias) {
        PlayerState current = state(playerId);
        DndRules.AliasValidation validation = DndRules.validateAlias(alias, current.aliases());
        if (validation != DndRules.AliasValidation.VALID) {
            return validation;
        }

        List<String> aliases = new ArrayList<>(current.aliases());
        aliases.add(alias.trim());
        players.put(playerId, new PlayerState(current.enabled(), List.copyOf(aliases)));
        save(playerId);
        return DndRules.AliasValidation.VALID;
    }

    public boolean removeAlias(UUID playerId, String alias) {
        String normalized = DndRules.normalize(alias);
        PlayerState current = state(playerId);
        List<String> aliases = new ArrayList<>(current.aliases());
        boolean removed = aliases.removeIf(existing ->
                DndRules.normalize(existing).equals(normalized));
        if (removed) {
            players.put(playerId, new PlayerState(current.enabled(), List.copyOf(aliases)));
            save(playerId);
        }
        return removed;
    }

    public void clearAliases(UUID playerId) {
        PlayerState current = state(playerId);
        players.put(playerId, new PlayerState(current.enabled(), List.of()));
        save(playerId);
    }

    public void onChat(AsyncChatEvent event) {
        UUID senderId = event.getPlayer().getUniqueId();
        String text = PlainTextComponentSerializer.plainText().serialize(event.message());
        Bukkit.getScheduler().runTask(plugin, () -> handleChat(senderId, text));
    }

    public void onJoin(PlayerJoinEvent event) {
        reconcileVisibility();
        Bukkit.getScheduler().runTask(plugin, this::reconcileVisibility);
    }

    public void onQuit(PlayerQuitEvent event) {
        UUID playerId = event.getPlayer().getUniqueId();
        lastChatWarnings.keySet().removeIf(key ->
                key.senderId().equals(playerId) || key.targetId().equals(playerId));
        for (Player viewer : Bukkit.getOnlinePlayers()) {
            viewer.showPlayer(plugin, event.getPlayer());
        }
    }

    public boolean summonTestEntity(Player player) {
        if (testEntity != null && testEntity.isValid() && !testEntity.isDead()) {
            return false;
        }

        testEntityName = "DNDTest-" + ThreadLocalRandom.current().nextInt(1000, 10000);
        Location location = player.getLocation();
        testEntity = player.getWorld().spawn(location, ArmorStand.class, stand -> {
            stand.setGravity(false);
            stand.setPersistent(false);
            stand.customName(Component.text(testEntityName));
            stand.setCustomNameVisible(true);
        });
        return true;
    }

    public void removeTestEntity() {
        if (testEntity != null && testEntity.isValid()) {
            testEntity.remove();
        }
        testEntity = null;
        testEntityName = null;
    }

    public boolean hasTestEntity() {
        return testEntity != null && testEntity.isValid() && !testEntity.isDead();
    }

    public String testEntityName() {
        return testEntityName;
    }

    @Override
    public void close() {
        warningTask.cancel();
        removeTestEntity();
        for (Player viewer : Bukkit.getOnlinePlayers()) {
            for (Player target : Bukkit.getOnlinePlayers()) {
                if (viewer != target) {
                    viewer.showPlayer(plugin, target);
                }
            }
        }
        lastChatWarnings.clear();
    }

    private void handleChat(UUID senderId, String text) {
        Player sender = Bukkit.getPlayer(senderId);
        if (sender == null || !sender.isOnline()) {
            return;
        }

        for (Player target : Bukkit.getOnlinePlayers()) {
            if (target.getUniqueId().equals(senderId) || !isEnabled(target.getUniqueId())) {
                continue;
            }
            if (matchesPlayer(text, target)) {
                sendChatWarning(sender, target.getUniqueId(), target.getName());
            }
        }

        if (hasTestEntity() && DndRules.matches(text, testEntityName)) {
            sendTestWarning(sender);
        }
    }

    private boolean matchesPlayer(String message, Player player) {
        if (DndRules.matches(message, player.getName())) {
            return true;
        }
        for (String alias : aliases(player.getUniqueId())) {
            if (DndRules.matches(message, alias)) {
                return true;
            }
        }
        return false;
    }

    private void sendChatWarning(Player sender, UUID targetId, String targetName) {
        if (!canSendNotice(sender.getUniqueId(), targetId)) {
            return;
        }
        messages.send(sender, "dnd.chat-warning",
                "&8[&6DND&8] &e{name} &7is currently not accepting interruptions.",
                Map.of("name", targetName));
    }

    private void sendTestWarning(Player sender) {
        UUID testId = testEntity.getUniqueId();
        if (!canSendNotice(sender.getUniqueId(), testId)) {
            return;
        }
        messages.send(sender, "dnd.test-chat-warning",
                "&8[&6DND&8] &e{name} &7is currently not accepting interruptions.",
                Map.of("name", testEntityName));
    }

    private boolean canSendNotice(UUID senderId, UUID targetId) {
        long now = System.nanoTime();
        NotificationKey key = new NotificationKey(senderId, targetId);
        Long lastNotice = lastChatWarnings.get(key);
        if (lastNotice != null && DndRules.isCoolingDown(lastNotice, now)) {
            return false;
        }
        lastChatWarnings.put(key, now);
        return true;
    }

    private void showNearbyWarnings() {
        long now = System.nanoTime();
        lastChatWarnings.entrySet().removeIf(entry ->
                now - entry.getValue() > OLD_NOTICE_RETENTION_NANOS);

        for (Player viewer : Bukkit.getOnlinePlayers()) {
            List<String> nearby = new ArrayList<>();
            for (Player target : Bukkit.getOnlinePlayers()) {
                if (target == viewer || !isEnabled(target.getUniqueId())) {
                    continue;
                }
                if (isWithinWarningDistance(viewer.getLocation(), target.getLocation())) {
                    nearby.add(target.getName());
                }
            }

            if (hasTestEntity()
                    && isWithinWarningDistance(viewer.getLocation(), testEntity.getLocation())) {
                nearby.add(testEntityName);
            }
            if (!nearby.isEmpty()) {
                String names = formatNames(nearby);
                actionbarHandler.showComponent(viewer,
                        messages.component(viewer, "dnd.nearby-warning",
                                "&6DND &8| &e{names} &7is currently not accepting interruptions.",
                                Map.of("names", names)),
                        ACTIONBAR_PRIORITY, WARNING_DURATION, false);
            }
        }
    }

    private boolean isWithinWarningDistance(Location viewer, Location target) {
        return viewer.getWorld().equals(target.getWorld())
                && viewer.distanceSquared(target) <= (double) warningDistance * warningDistance;
    }

    private String formatNames(List<String> names) {
        if (names.size() == 1) {
            return names.getFirst();
        }
        if (names.size() == 2) {
            return names.get(0) + " and " + names.get(1);
        }
        return String.join(", ", names.subList(0, names.size() - 1))
                + ", and " + names.getLast();
    }

    private void reconcileVisibility() {
        for (Player viewer : Bukkit.getOnlinePlayers()) {
            for (Player target : Bukkit.getOnlinePlayers()) {
                if (viewer == target) {
                    continue;
                }
                if (isEnabled(target.getUniqueId())) {
                    viewer.hidePlayer(plugin, target);
                } else {
                    viewer.showPlayer(plugin, target);
                }
            }
        }
    }

    private PlayerState state(UUID playerId) {
        return players.getOrDefault(playerId, new PlayerState(false, List.of()));
    }

    private void save(UUID playerId) {
        PlayerState playerState = state(playerId);
        String path = CONFIG_PATH + playerId;
        plugin.getConfig().set(path + ".enabled", playerState.enabled());
        plugin.getConfig().set(path + ".aliases", playerState.aliases());
        plugin.saveConfig();
    }

    private record PlayerState(boolean enabled, List<String> aliases) {
    }

    private record NotificationKey(UUID senderId, UUID targetId) {
    }
}
