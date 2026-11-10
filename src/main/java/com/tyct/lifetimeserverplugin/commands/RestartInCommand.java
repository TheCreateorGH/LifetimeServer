package com.tyct.lifetimeserverplugin.commands;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitRunnable;
import org.jetbrains.annotations.NotNull;

import com.tyct.lifetimeserverplugin.utils.MessageSender;
import com.tyct.lifetimeserverplugin.utils.TimeUtil;

public class RestartInCommand implements CommandExecutor {

    private final JavaPlugin plugin = JavaPlugin.getProvidingPlugin(getClass());
    private final MessageSender ms = new MessageSender();

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label,
            @NotNull String[] args) {
        if (args.length == 0) {
            ms.send(sender, "messages.restart.usage", "&cUsage: /restartin <time|now>");
            return true;
        }

        String input = args[0];

        if (input.equalsIgnoreCase("now")) {
            ms.send(sender, "messages.restart.stopping", "&cServer is stopping now...");
            Bukkit.shutdown();
            return true;
        }

        if (input.startsWith("-")) {
            ms.send(sender, "messages.restart.nonegative", "&cThe Time can't be negative!");
            return true;
        }

        try {
            Duration delay = TimeUtil.parseDuration(input);

            startShutdownCountdown(delay);
            ms.send(sender, "&aRestart-Countdown successfully started.");

        } catch (IllegalArgumentException e) {
            ms.send(sender, "&cError: &7" + e.getMessage());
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
                ms.send(Bukkit.getConsoleSender(), "&cIllegal Time String found: " + timeStr);
            }
        }

        new BukkitRunnable() {
            private Duration remaining = initialDuration;

            @Override
            public void run() {
                if (remaining.isZero() || remaining.isNegative()) {
                    cancel();
                    Bukkit.shutdown();
                    return;
                }

                if (notificationDurations.contains(remaining)) {
                    String formattedTime = formatDuration(remaining);
                    ms.broadcast("&fRestart in &6" + formattedTime + "&f!");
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
}
