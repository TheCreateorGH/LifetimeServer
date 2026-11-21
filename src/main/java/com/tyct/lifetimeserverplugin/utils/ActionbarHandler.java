package com.tyct.lifetimeserverplugin.utils;

import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;

public final class ActionbarHandler implements AutoCloseable {
    private static final long RENDER_PERIOD_TICKS = 2L;
    private static final Map<JavaPlugin, ActionbarHandler> INSTANCES = new WeakHashMap<>();

    private final JavaPlugin plugin;
    private final Map<UUID, ActionbarQueue> messages = new HashMap<>();
    private final BukkitTask renderTask;

    private ActionbarHandler(JavaPlugin plugin) {
        this.plugin = plugin;
        renderTask = plugin.getServer().getScheduler().runTaskTimer(
                plugin, this::render, 0L, RENDER_PERIOD_TICKS);
    }

    public static synchronized ActionbarHandler get(JavaPlugin plugin) {
        return INSTANCES.computeIfAbsent(plugin, ActionbarHandler::new);
    }

    public static ActionbarHandler get() {
        return get(JavaPlugin.getProvidingPlugin(ActionbarHandler.class));
    }

    public void show(Player player, String message, int priority, Duration duration) {
        show(player, message, priority, duration, false);
    }

    public void send(Player player, String message, int priority, Duration duration) {
        show(player, message, priority, duration, false);
    }

    public void send(
            Player player, String message, int priority, Duration duration, boolean overwrite) {
        show(player, message, priority, duration, overwrite);
    }

    public void showComponent(
            Player player, Component message, int priority, Duration duration, boolean overwrite) {
        if (message == null || duration == null || duration.isZero() || duration.isNegative()) {
            throw new IllegalArgumentException("Action-bar message and positive duration are required.");
        }
        ActionbarQueue playerMessages = messages.computeIfAbsent(
                player.getUniqueId(), ignored -> new ActionbarQueue());
        playerMessages.addComponent(
                message, priority, System.nanoTime() + duration.toNanos(), overwrite);
    }

    public synchronized void show(
            Player player, String message, int priority, Duration duration, boolean overwrite) {
        if (message == null || duration == null || duration.isZero() || duration.isNegative()) {
            throw new IllegalArgumentException("Action-bar message and positive duration are required.");
        }

        ActionbarQueue playerMessages = messages.computeIfAbsent(
                player.getUniqueId(), ignored -> new ActionbarQueue());
        playerMessages.add(message, priority, System.nanoTime() + duration.toNanos(), overwrite);
    }

    public void show(Player player, String message, int priority, long durationTicks) {
        show(player, message, priority, Duration.ofMillis(durationTicks * 50L));
    }

    public void send(Player player, String message, int priority, long durationTicks) {
        show(player, message, priority, durationTicks, false);
    }

    public void send(
            Player player, String message, int priority, long durationTicks, boolean overwrite) {
        show(player, message, priority, durationTicks, overwrite);
    }

    public void show(
            Player player, String message, int priority, long durationTicks, boolean overwrite) {
        show(player, message, priority, Duration.ofMillis(durationTicks * 50L), overwrite);
    }

    public synchronized void clear(Player player) {
        messages.remove(player.getUniqueId());
        player.sendActionBar(Component.empty());
    }

    public synchronized void clear(Player player, int priority) {
        ActionbarQueue playerMessages = messages.get(player.getUniqueId());
        if (playerMessages == null) {
            return;
        }
        playerMessages.clearAtOrBelow(priority);
        if (playerMessages.isEmpty()) {
            messages.remove(player.getUniqueId());
            player.sendActionBar(Component.empty());
        }
    }

    public void onPlayerQuit(PlayerQuitEvent event) {
        synchronized (this) {
            messages.remove(event.getPlayer().getUniqueId());
        }
    }

    @Override
    public synchronized void close() {
        renderTask.cancel();
        for (UUID playerId : messages.keySet()) {
            Player player = plugin.getServer().getPlayer(playerId);
            if (player != null) {
                player.sendActionBar(Component.empty());
            }
        }
        messages.clear();
        synchronized (ActionbarHandler.class) {
            INSTANCES.remove(plugin);
        }
    }

    private synchronized void render() {
        long now = System.nanoTime();
        messages.entrySet().removeIf(entry -> {
            entry.getValue().current(now);
            return entry.getValue().isEmpty();
        });

        for (Map.Entry<UUID, ActionbarQueue> entry : messages.entrySet()) {
            Player player = plugin.getServer().getPlayer(entry.getKey());
            if (player == null || !player.isOnline()) {
                continue;
            }
            ActionbarQueue.Entry current = entry.getValue().current(now);
            if (current == null) {
                continue;
            }
            player.sendActionBar(current.component() != null
                    ? current.component()
                    : LegacyComponentSerializer.legacyAmpersand().deserialize(current.message()));
        }
    }
}
