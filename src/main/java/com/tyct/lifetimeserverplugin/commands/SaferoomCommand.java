package com.tyct.lifetimeserverplugin.commands;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import com.tyct.lifetimeserverplugin.manager.SaferoomManager;
import com.tyct.lifetimeserverplugin.utils.MessageSender;

public final class SaferoomCommand implements CommandExecutor, TabCompleter {
    private static final String ADMIN_PERMISSION = "lts.saferoom.admin";

    private final SaferoomManager manager;
    private final MessageSender messages = new MessageSender();

    public SaferoomCommand(SaferoomManager manager) {
        this.manager = manager;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        return switch (command.getName().toLowerCase()) {
            case "saferoom" -> teleport(sender);
            case "saferoomlist" -> updateList(sender, args);
            case "saferoomlistview" -> viewList(sender);
            default -> false;
        };
    }

    private boolean teleport(CommandSender sender) {
        if (!(sender instanceof Player player)
                || !(player.hasPermission(ADMIN_PERMISSION) || manager.isAllowed(player.getName()))) {
            return true;
        }

        World world = Bukkit.getWorld("minigames");
        if (world == null) {
            Bukkit.getLogger().warning("Cannot teleport to saferoom: world minigames is not loaded.");
            return true;
        }
        player.teleport(new Location(world, 92.99, -60.00, 249.41, -180.0f, 0.90f));
        return true;
    }

    private boolean updateList(CommandSender sender, String[] args) {
        if (!sender.hasPermission(ADMIN_PERMISSION)) {
            return true;
        }
        if (args.length != 2 || (!args[0].equalsIgnoreCase("add")
                && !args[0].equalsIgnoreCase("remove"))) {
            messages.send(sender, "saferoom.usage",
                    "&7Usage: /saferoomlist <add|remove> <player>");
            return true;
        }

        String name = args[1];
        if (args[0].equalsIgnoreCase("add")) {
            if (manager.add(name)) {
                messages.send(sender, "saferoom.added",
                        "&a{name} was added to the saferoom list.",
                        Map.of("name", name));
            } else {
                messages.send(sender, "saferoom.already-added",
                        "&c{name} is already on the list.",
                        Map.of("name", name));
            }
        } else if (manager.remove(name)) {
            messages.send(sender, "saferoom.removed",
                    "&c{name} was removed from the saferoom list.",
                    Map.of("name", name));
        } else {
            messages.send(sender, "saferoom.not-added",
                    "&c{name} is not on the list.",
                    Map.of("name", name));
        }
        return true;
    }

    private boolean viewList(CommandSender sender) {
        if (!sender.hasPermission(ADMIN_PERMISSION)) {
            return true;
        }
        messages.send(sender, "saferoom.list-header",
                "&6Players allowed to use /saferoom:");
        if (manager.names().isEmpty()) {
            messages.send(sender, "saferoom.list-empty", "&7No players are allowed.");
        } else {
            manager.names().forEach(name -> messages.send(sender, "saferoom.list-entry",
                    "&e- {name}", Map.of("name", name)));
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(
            CommandSender sender, Command command, String alias, String[] args) {
        if (!command.getName().equalsIgnoreCase("saferoomlist")) {
            return List.of();
        }
        if (args.length == 1) {
            return List.of("add", "remove").stream()
                    .filter(value -> value.startsWith(args[0].toLowerCase(Locale.ROOT)))
                    .toList();
        }
        if (args.length == 2 && (args[0].equalsIgnoreCase("add")
                || args[0].equalsIgnoreCase("remove"))) {
            List<String> names = new ArrayList<>();
            Bukkit.getOnlinePlayers().forEach(player -> names.add(player.getName()));
            return names.stream()
                    .filter(value -> value.toLowerCase(Locale.ROOT)
                            .startsWith(args[1].toLowerCase(Locale.ROOT)))
                    .toList();
        }
        return List.of();
    }
}
