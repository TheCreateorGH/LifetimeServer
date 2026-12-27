package com.tyct.lifetimeserverplugin.commands;

import com.tyct.lifetimeserverplugin.manager.GroupManager;
import com.tyct.lifetimeserverplugin.utils.MessageSender;
import com.tyct.lifetimeserverplugin.utils.TabPresets;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.Map;

public final class GroupCommand implements TabExecutor {
    private final MessageSender messages = new MessageSender();
    private final GroupManager groups;

    public GroupCommand(GroupManager groups) {
        this.groups = groups;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            messages.send(sender, "groups.player-only",
                    "&cOnly players can use this command.", Map.of());
            return true;
        }
        if (args.length == 0) {
            groups.info(player);
            return true;
        }
        switch (args[0].toLowerCase()) {
            case "create" -> {
                if (args.length != 2) {
                    messages.send(player, "groups.create-usage",
                            "&cUsage: &e/group create <name>", Map.of());
                    return true;
                }
                if (!GroupManager.isValidGroupName(args[1])) {
                    messages.send(player, "groups.invalid-name",
                            "&cGroup names may only contain letters, numbers, underscores, and hyphens.",
                            Map.of());
                    return true;
                }
                groups.create(player, args[1]);
            }
            case "invite" -> {
                if (args.length != 2) {
                    messages.send(player, "groups.invite-usage",
                            "&cUsage: &e/group invite <player>", Map.of());
                    return true;
                }
                groups.invite(player, args[1]);
            }
            case "accept" -> {
                if (args.length != 1) {
                    messages.send(player, "groups.fallback",
                            "&7/group create <name> | invite <player> | accept | leave | info | kick <player> | disband",
                            Map.of());
                    return true;
                }
                groups.accept(player);
            }
            case "leave" -> {
                if (args.length != 1) {
                    messages.send(player, "groups.fallback",
                            "&7/group create <name> | invite <player> | accept | leave | info | kick <player> | disband",
                            Map.of());
                    return true;
                }
                groups.leave(player);
            }
            case "info" -> {
                if (args.length != 1) {
                    messages.send(player, "groups.fallback",
                            "&7/group create <name> | invite <player> | accept | leave | info | kick <player> | disband",
                            Map.of());
                    return true;
                }
                groups.info(player);
            }
            case "kick" -> {
                if (args.length != 2) {
                    messages.send(player, "groups.kick-usage",
                            "&cUsage: &e/group kick <player>", Map.of());
                    return true;
                }
                groups.kick(player, args[1]);
            }
            case "disband" -> {
                if (args.length != 1) {
                    messages.send(player, "groups.fallback",
                            "&7/group create <name> | invite <player> | accept | leave | info | kick <player> | disband",
                            Map.of());
                    return true;
                }
                groups.disband(player);
            }
            default -> messages.send(player, "groups.fallback",
                    "&7/group create <name> | invite <player> | accept | leave | info | kick <player> | disband",
                    Map.of());
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (!(sender instanceof Player player)) {
            return List.of();
        }
        if (args.length == 1) {
            return TabPresets.options(args[0], "create", "invite", "accept", "leave", "info", "kick", "disband");
        }
        if (args.length == 2 && (args[0].equalsIgnoreCase("invite") || args[0].equalsIgnoreCase("kick"))) {
            return TabPresets.onlinePlayers(args[1]);
        }
        return List.of();
    }
}