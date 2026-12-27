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
import java.util.stream.Collectors;

public final class GroupAdminCommand implements TabExecutor {
    private static final String PERMISSION = "lts.groups.admin";
    private final MessageSender messages = new MessageSender();
    private final GroupManager groups;

    public GroupAdminCommand(GroupManager groups) {
        this.groups = groups;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            messages.send(sender, "groups.admin-no-permission",
                    "&cYou do not have permission to do that.", Map.of());
            return true;
        }
        if (!player.hasPermission(PERMISSION)) {
            messages.send(player, "groups.admin-no-permission",
                    "&cYou do not have permission to do that.", Map.of());
            return true;
        }
        if (args.length == 0) {
            groups.adminList(player);
            return true;
        }
        switch (args[0].toLowerCase()) {
            case "list" -> groups.adminList(player);
            case "info" -> {
                if (args.length != 2) {
                    messages.send(player, "groups.admin-info-usage",
                            "&cUsage: &e/group-admin info <group>", Map.of());
                    return true;
                }
                groups.adminInfo(player, args[1]);
            }
            case "remove" -> {
                if (args.length != 2) {
                    messages.send(player, "groups.admin-remove-usage",
                            "&cUsage: &e/group-admin remove <player>", Map.of());
                    return true;
                }
                groups.adminRemove(player, args[1]);
            }
            case "disband" -> {
                if (args.length != 2) {
                    messages.send(player, "groups.admin-disband-usage",
                            "&cUsage: &e/group-admin disband <group>", Map.of());
                    return true;
                }
                groups.adminDisband(player, args[1]);
            }
            case "add" -> {
                if (args.length != 3) {
                    messages.send(player, "groups.admin-add-usage",
                            "&cUsage: &e/group-admin add <player> <group>", Map.of());
                    return true;
                }
                groups.adminAdd(player, args[1], args[2]);
            }
            case "promote" -> {
                if (args.length != 2) {
                    messages.send(player, "groups.admin-promote-usage",
                            "&cUsage: &e/group-admin promote <player>", Map.of());
                    return true;
                }
                groups.adminPromote(player, args[1]);
            }
            default -> messages.send(player, "groups.admin-fallback",
                    "&7/group-admin list | info <group> | remove <player> | disband <group> | add <player> <group> | promote <player>",
                    Map.of());
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (!(sender instanceof Player player) || !player.hasPermission(PERMISSION)) {
            return List.of();
        }
        if (args.length == 1) {
            return TabPresets.options(args[0], "list", "info", "remove", "disband", "add", "promote");
        }
        if (args.length == 2) {
            return switch (args[0].toLowerCase()) {
                case "info", "disband", "promote" -> groupNames(args[1]);
                case "remove", "add" -> TabPresets.onlinePlayers(args[1]);
                default -> List.of();
            };
        }
        if (args.length == 3 && args[0].equalsIgnoreCase("add")) {
            return groupNames(args[2]);
        }
        return List.of();
    }

    private List<String> groupNames(String prefix) {
        return groups.groups().stream()
                .map(group -> group.name())
                .filter(name -> name.toLowerCase().startsWith(prefix.toLowerCase()))
                .collect(Collectors.toList());
    }
}