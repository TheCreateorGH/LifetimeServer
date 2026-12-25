package com.tyct.lifetimeserverplugin.commands;

import com.google.gson.GsonBuilder;
import com.tyct.lifetimeserverplugin.manager.PlayerInfoManager;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * /pinfo <player> [--watch] [--export]
 * Nur für Admins (playerinfo.admin).
 */
public final class PlayerInfoCommand implements CommandExecutor, TabCompleter {

    private final JavaPlugin plugin;
    private final PlayerInfoManager manager;
    private final Map<UUID, BukkitTask> watchTasks = new ConcurrentHashMap<>();
    private final Map<UUID, UUID> watchTargets = new ConcurrentHashMap<>();

    public PlayerInfoCommand(JavaPlugin plugin, PlayerInfoManager manager) {
        this.plugin = plugin;
        this.manager = manager;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("lts.playerinfo.admin")) {
            sender.sendMessage(Component.text("Keine Berechtigung.", NamedTextColor.RED));
            return true;
        }
        if (args.length < 1) {
            sender.sendMessage(Component.text("Usage: /pinfo <player> [--watch] [--export]",
                    NamedTextColor.YELLOW));
            return true;
        }

        String targetName = args[0];
        boolean watch = false, export = false;
        for (int i = 1; i < args.length; i++) {
            if (args[i].equalsIgnoreCase("--watch")) watch = true;
            else if (args[i].equalsIgnoreCase("--export")) export = true;
        }

        boolean includeNetwork = sender.hasPermission("lts.playerinfo.admin.network");
        boolean includeChat = sender.hasPermission("lts.playerinfo.admin.chat");

        // ---- Watch-Modus ----
        if (watch) {
            if (!(sender instanceof Player admin)) {
                sender.sendMessage(Component.text("--watch benötigt einen Spieler als Absender.",
                        NamedTextColor.RED));
                return true;
            }
            Player target = Bukkit.getPlayerExact(targetName);
            if (target == null) {
                sender.sendMessage(Component.text("Spieler ist nicht online.", NamedTextColor.RED));
                return true;
            }
            toggleWatch(admin, target);
            return true;
        }

        // ---- Snapshot ----
        PlayerInfoManager.Snapshot snapshot;
        Player online = Bukkit.getPlayerExact(targetName);
        if (online != null) {
            snapshot = manager.buildSnapshot(online, includeNetwork, includeChat);
        } else {
            OfflinePlayer offline = Bukkit.getOfflinePlayer(targetName);
            snapshot = manager.buildOfflineSnapshot(offline.getUniqueId());
        }

        // ---- Export ----
        if (export) {
            String json = new GsonBuilder().setPrettyPrinting().create()
                    .toJson(snapshot.sections());
            sender.sendMessage(Component.text("=== JSON Export " + snapshot.name() + " ===",
                    NamedTextColor.GOLD));
            sender.sendMessage(Component.text(json, NamedTextColor.GRAY));
            postWebhook(snapshot.name(), json);
            return true;
        }

        // ---- Normale Ausgabe ----
        render(sender, snapshot);
        return true;
    }

    private void render(CommandSender sender, PlayerInfoManager.Snapshot snapshot) {
        sender.sendMessage(Component.text(
                "=== PlayerInfo: " + snapshot.name()
                        + (snapshot.online() ? " (online)" : " (offline)") + " ===",
                NamedTextColor.GOLD));
        for (var entry : snapshot.sections().entrySet()) {
            sender.sendMessage(Component.text("", NamedTextColor.WHITE));
            sender.sendMessage(Component.text("▸ " + entry.getKey(), NamedTextColor.AQUA));
            for (String line : entry.getValue()) {
                sender.sendMessage(Component.text("  " + line, NamedTextColor.GRAY));
            }
        }
    }

    // =====================================================================
    // --watch
    // =====================================================================

    private void toggleWatch(Player admin, Player target) {
        UUID adminId = admin.getUniqueId();
        BukkitTask existing = watchTasks.remove(adminId);
        if (existing != null) {
            existing.cancel();
            watchTargets.remove(adminId);
            admin.sendMessage(Component.text("Watch beendet.", NamedTextColor.YELLOW));
            return;
        }

        watchTargets.put(adminId, target.getUniqueId());
        BukkitTask task = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            if (!admin.isOnline()) {
                stopWatch(adminId);
                return;
            }
            Player t = Bukkit.getPlayer(target.getUniqueId());
            if (t == null || !t.isOnline()) {
                admin.sendActionBar(Component.text("Watch: Ziel offline", NamedTextColor.RED));
                stopWatch(adminId);
                return;
            }

            var loc = t.getLocation();
            var vel = t.getVelocity();
            double speed = Math.hypot(vel.getX(), vel.getZ()) * 20.0;
            var in = manager.getInputState(t.getUniqueId());

            String input;
            if (in == null) {
                input = "n/a";
            } else {
                StringBuilder sb = new StringBuilder();
                if (in.forward()) sb.append('W');
                if (in.backward()) sb.append('S');
                if (in.left()) sb.append('A');
                if (in.right()) sb.append('D');
                if (in.jump()) sb.append('J');
                if (in.sneak()) sb.append("Sn");
                if (in.sprint()) sb.append("Sp");
                input = sb.length() == 0 ? "-" : sb.toString();
            }

            var maxHpAttr = t.getAttribute(org.bukkit.attribute.Attribute.MAX_HEALTH);
            double maxHp = maxHpAttr != null ? maxHpAttr.getValue() : 20.0;

            String line = String.format(
                    "%s | Pos %.1f/%.1f/%.1f | Speed %.2f b/s | Input %s | Ping %dms | HP %.1f/%.1f",
                    t.getName(), loc.getX(), loc.getY(), loc.getZ(), speed, input,
                    t.getPing(), t.getHealth(), maxHp);
            admin.sendActionBar(Component.text(line, NamedTextColor.YELLOW));
        }, 0L, 10L); // alle 10 Ticks

        watchTasks.put(adminId, task);
        admin.sendMessage(Component.text("Watch gestartet für " + target.getName()
                + " – erneut /pinfo <name> --watch zum Beenden.", NamedTextColor.GREEN));
    }

    public void stopWatch(UUID adminId) {
        BukkitTask task = watchTasks.remove(adminId);
        if (task != null) task.cancel();
        watchTargets.remove(adminId);
    }

    public void stopAllWatches() {
        watchTasks.values().forEach(BukkitTask::cancel);
        watchTasks.clear();
        watchTargets.clear();
    }

    // =====================================================================
    // Webhook (optional)
    // =====================================================================

    private void postWebhook(String name, String json) {
        String url = plugin.getConfig().getString("webhook-url", "");
        if (url == null || url.isBlank()) return;
        try {
            String payload = "{\"username\":\"PlayerInfo\",\"content\":\"```json\\n"
                    + json.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n")
                    + "\\n```\"}";
            HttpClient client = HttpClient.newHttpClient();
            HttpRequest req = HttpRequest.newBuilder(URI.create(url))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(payload))
                    .build();
            client.sendAsync(req, HttpResponse.BodyHandlers.discarding());
            plugin.getLogger().info("Webhook-Export für " + name + " gesendet.");
        } catch (Throwable t) {
            plugin.getLogger().warning("Webhook fehlgeschlagen: " + t.getMessage());
        }
    }

    // =====================================================================
    // Tab-Completion
    // =====================================================================

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (!sender.hasPermission("lts.playerinfo.admin")) return List.of();
        if (args.length == 1) {
            return Bukkit.getOnlinePlayers().stream()
                    .map(Player::getName)
                    .filter(n -> n.toLowerCase().startsWith(args[0].toLowerCase()))
                    .toList();
        }
        if (args.length >= 2) {
            List<String> flags = new ArrayList<>();
            String prefix = args[args.length - 1].toLowerCase();
            if ("--watch".startsWith(prefix)) flags.add("--watch");
            if ("--export".startsWith(prefix)) flags.add("--export");
            return flags;
        }
        return List.of();
    }
}