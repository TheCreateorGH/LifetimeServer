package com.tyct.lifetimeserverplugin.commands;

import com.tyct.lifetimeserverplugin.LifetimeServer;
import com.tyct.lifetimeserverplugin.orewatch.OreWatchDatabase;
import com.tyct.lifetimeserverplugin.orewatch.OreWatchManager;
import com.tyct.lifetimeserverplugin.utils.MessageSender;
import com.tyct.lifetimeserverplugin.utils.TabPresets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletionException;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;

public final class OreWatchCommand implements TabExecutor {
    private static final Set<String> REVIEW_STATUSES = Set.of("reviewing", "cleared", "watching");
    private final LifetimeServer plugin;
    private final OreWatchManager manager;
    private final MessageSender messages;

    public OreWatchCommand(LifetimeServer plugin, OreWatchManager manager) {
        this.plugin = plugin;
        this.manager = manager;
        this.messages = plugin.getMessageSender();
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("lts.orewatch.admin")) {
            messages.sendPath(sender, "orewatch.no-permission");
            return true;
        }
        if (args.length == 0) {
            sendUsage(sender);
            return true;
        }
        if (args[0].equalsIgnoreCase("top")) {
            showTop(sender, args);
        } else if (args[0].equalsIgnoreCase("review")) {
            addReview(sender, args);
        } else {
            showPlayer(sender, args);
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(
            CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            List<String> choices = new ArrayList<>(List.of("top", "review"));
            choices.addAll(TabPresets.onlinePlayers());
            return TabPresets.matching(args[0], choices);
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("review")) {
            return TabPresets.onlinePlayers(args[1]);
        }
        if (args.length == 3 && args[0].equalsIgnoreCase("review")) {
            return TabPresets.matching(args[2], List.of("reviewing", "cleared", "watching"));
        }
        return List.of();
    }

    private void showTop(CommandSender sender, String[] args) {
        if (args.length > 2) {
            sendUsage(sender);
            return;
        }
        int limit = 10;
        if (args.length == 2) {
            try {
                limit = Integer.parseInt(args[1]);
            } catch (NumberFormatException exception) {
                sendUsage(sender);
                return;
            }
        }
        if (limit < 1 || limit > 20) {
            messages.send(sender, "orewatch.limit", "&cLimit must be between 1 and 20.");
            return;
        }
        manager.topPlayers(limit).whenComplete((players, error) -> runOnMain(() -> {
            if (error != null) {
                sendDatabaseError(sender, error);
                return;
            }
            messages.send(sender, "orewatch.top-header",
                    "&eOre Watch top scores (&f{count}&e):",
                    Map.of("count", Integer.toString(players.size())));
            for (int index = 0; index < players.size(); index++) {
                OreWatchDatabase.PlayerSummary player = players.get(index);
                messages.send(sender, "orewatch.top-entry",
                        "&7{rank}. &f{name} &8- &e{score} &7(level {level})",
                        Map.of(
                                "rank", Integer.toString(index + 1),
                                "name", player.name(),
                                "score", format(player.score()),
                                "level", Integer.toString(player.level())));
            }
            if (players.isEmpty()) {
                messages.sendPath(sender, "orewatch.no-data");
            }
        }));
    }

    private void showPlayer(CommandSender sender, String[] args) {
        if (args.length != 1) {
            sendUsage(sender);
            return;
        }
        manager.playerReport(args[0]).whenComplete((report, error) -> runOnMain(() -> {
            if (error != null) {
                sendDatabaseError(sender, error);
                return;
            }
            if (report == null) {
                messages.send(sender, "orewatch.player-not-found",
                        "&cNo Ore Watch record found for {player}.",
                        Map.of("player", args[0]));
                return;
            }
            OreWatchDatabase.PlayerSummary player = report.player();
            messages.send(sender, "orewatch.player-header",
                    "&eOre Watch: &f{name} &8- &e{score} &7(level {level})",
                    Map.of(
                            "name", player.name(),
                            "score", format(player.score()),
                            "level", Integer.toString(player.level())));
            for (OreWatchDatabase.VeinSummary vein : report.veins()) {
                messages.send(sender, "orewatch.vein-entry",
                        "&7{time} &f{ore} x{count} &8@ &7{world} {x},{y},{z} &8- &e{score} &7(total {total}; size {size}; air {air}; fluid {fluid}; streak {streak}; stone {stone}; turn {turn})",
                        Map.ofEntries(
                                Map.entry("time", Instant.ofEpochMilli(vein.timestamp()).toString()),
                                Map.entry("ore", vein.ore()),
                                Map.entry("count", Integer.toString(vein.count())),
                                Map.entry("world", vein.world() == null ? "?" : vein.world()),
                                Map.entry("x", Integer.toString(vein.x())),
                                Map.entry("y", Integer.toString(vein.y())),
                                Map.entry("z", Integer.toString(vein.z())),
                                Map.entry("score", format(vein.veinScore())),
                                Map.entry("total", format(vein.suspicionValue())),
                                Map.entry("size", Integer.toString(vein.veinSize())),
                                Map.entry("air", Boolean.toString(vein.exposedAir())),
                                Map.entry("fluid", Boolean.toString(vein.exposedFluid())),
                                Map.entry("streak", Integer.toString(vein.sameOreStreak())),
                                Map.entry("stone", Integer.toString(vein.blocksSinceLastOre())),
                                Map.entry("turn", format(vein.turnAngle()))));
            }
            for (OreWatchDatabase.ReviewEntry review : report.reviews()) {
                messages.send(sender, "orewatch.review-entry",
                        "&8Review &7{status} by {reviewer} at {time}: {note}",
                        Map.of(
                                "status", review.status(),
                                "reviewer", review.reviewer(),
                                "time", Instant.ofEpochMilli(review.timestamp()).toString(),
                                "note", review.note() == null ? "" : review.note()));
            }
        }));
    }

    private void addReview(CommandSender sender, String[] args) {
        if (args.length < 3 || !args[0].equalsIgnoreCase("review")) {
            sendUsage(sender);
            return;
        }
        String status = args[2].toLowerCase(Locale.ROOT);
        if (!REVIEW_STATUSES.contains(status)) {
            messages.send(sender, "orewatch.review-status",
                    "&cStatus must be reviewing, cleared, or watching.");
            return;
        }
        String note = args.length == 3
                ? ""
                : String.join(" ", java.util.Arrays.copyOfRange(args, 3, args.length));
        String reviewer = sender.getName();
        manager.review(args[1], status, reviewer, note).whenComplete((saved, error) -> runOnMain(() -> {
            if (error != null) {
                sendDatabaseError(sender, error);
            } else if (!saved) {
                messages.send(sender, "orewatch.player-not-found",
                        "&cNo Ore Watch record found for {player}.",
                        Map.of("player", args[1]));
            } else {
                messages.send(sender, "orewatch.review-saved",
                        "&aReview entry saved for {player}.",
                        Map.of("player", args[1]));
            }
        }));
    }

    private void sendUsage(CommandSender sender) {
        messages.sendPath(sender, "orewatch.usage");
    }

    private void sendDatabaseError(CommandSender sender, Throwable error) {
        Throwable cause = error instanceof CompletionException && error.getCause() != null
                ? error.getCause()
                : error;
        plugin.getLogger().warning("Ore Watch request failed: " + cause.getMessage());
        messages.sendPath(sender, "orewatch.database-error");
    }

    private void runOnMain(Runnable task) {
        if (plugin.isEnabled()) {
            plugin.getServer().getScheduler().runTask(plugin, task);
        }
    }

    private static String format(double value) {
        return String.format(Locale.ROOT, "%.2f", value);
    }
}
