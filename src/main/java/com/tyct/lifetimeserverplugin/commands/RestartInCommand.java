package com.tyct.lifetimeserverplugin.commands;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;
import org.jetbrains.annotations.NotNull;

import com.tyct.lifetimeserverplugin.utils.MessageSender;
import com.tyct.lifetimeserverplugin.utils.TimeUtil;

public class RestartInCommand implements CommandExecutor {

    private final JavaPlugin plugin = JavaPlugin.getProvidingPlugin(getClass());
    private final MessageSender ms = new MessageSender();
    private BukkitTask countdownTask;

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label,
            @NotNull String[] args) {
        if (args.length == 0) {
            ms.send(sender, "messages.restart.usage",
                    "&cUsage: /restart-server <time|cancel>");
            return true;
        }

        String input = String.join(" ", args);

        if (input.equalsIgnoreCase("cancel")) {
            if (countdownTask == null) {
                ms.send(sender, "messages.restart.no-scheduled",
                        "&7There is no scheduled server restart.");
            } else {
                countdownTask.cancel();
                countdownTask = null;
                ms.send(sender, "messages.restart.cancelled",
                        "&aThe scheduled server restart was cancelled.");
            }
            return true;
        }

        if (input.startsWith("-")) {
            ms.send(sender, "messages.restart.nonegative", "&cThe Time can't be negative!");
            return true;
        }

        try {
            Duration delay = TimeUtil.parseDuration(input);

            if (delay.compareTo(Duration.ofSeconds(1)) <= 0) {
                ms.send(sender, "messages.restart.too-short",
                        "&cThe restart time must be greater than one second.");
                return true;
            }
            if (countdownTask != null) {
                ms.send(sender, "messages.restart.already-scheduled",
                        "&cA server restart is already scheduled.");
                return true;
            }

            startShutdownCountdown(delay);
            ms.broadcast("messages.restart.scheduled",
                    "&eServer restart scheduled in &c{time}&e.",
                    java.util.Map.of("time", formatDuration(delay)));
            ms.send(sender, "messages.restart.started",
                    "&aRestart countdown successfully started.");

        } catch (IllegalArgumentException e) {
            ms.send(sender, "messages.restart.invalid",
                    "&cInvalid restart time: &7{error}",
                    java.util.Map.of("error", e.getMessage()));
        }

        return true;
    }

    private void startShutdownCountdown(Duration initialDuration) {
        List<String> configTimes = plugin.getConfig().getStringList("restart-timer.notifications");
        List<Duration> notificationDurations = new ArrayList<>();

        for (String timeStr : configTimes) {
            try {
                notificationDurations.add(TimeUtil.parseDuration(timeStr));
            } catch (IllegalArgumentException ignored) {
                ms.send(Bukkit.getConsoleSender(), "messages.restart.illegal-notification",
                        "&cIllegal time string found: {time}",
                        java.util.Map.of("time", timeStr));
            }
        }

        countdownTask = new BukkitRunnable() {
            private Duration remaining = initialDuration;

            @Override
            public void run() {
                if (remaining.isZero() || remaining.isNegative()) {
                    cancel();
                    countdownTask = null;
                    ms.broadcast("messages.restart.restarting",
                            "&cThe server is restarting now.");
                    Bukkit.shutdown();
                    return;
                }

                broadcastActionbar(formatDuration(remaining));
                if (notificationDurations.contains(remaining)) {
                    ms.broadcast("messages.restart.notification",
                            "&fRestart in &6{time}&f!",
                            java.util.Map.of("time", formatDuration(remaining)));
                }

                remaining = remaining.minusSeconds(1);
            }
        }.runTaskTimer(plugin, 0L, 20L);
    }

    private String formatDuration(Duration duration) {
        long seconds = duration.getSeconds();
        if (seconds >= 60) {
            long minutes = seconds / 60;
            long remSeconds = seconds % 60;
            return remSeconds > 0 ? minutes + "m " + remSeconds + "s" : minutes + "m";
        }
        return seconds + "s";
    }

    private void broadcastActionbar(String time) {
        String rawMessage = ((com.tyct.lifetimeserverplugin.LifetimeServer) plugin)
                .getLanguage().getString("messages.restart.actionbar",
                        "&cServer restart in &e{time}")
                .replace("{time}", time);
        net.kyori.adventure.text.Component message =
                net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer
                        .legacyAmpersand().deserialize(rawMessage);
        for (Player player : Bukkit.getOnlinePlayers()) {
            player.sendActionBar(message);
        }
    }
}
