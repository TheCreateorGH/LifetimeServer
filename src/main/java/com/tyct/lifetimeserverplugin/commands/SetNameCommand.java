package com.tyct.lifetimeserverplugin.commands;

import com.tyct.lifetimeserverplugin.manager.NicknameManager;
import com.tyct.lifetimeserverplugin.utils.MessageSender;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;

import java.util.List;

public final class SetNameCommand implements TabExecutor {
    private static final String PERMISSION = "lts.nickname.admin";
    private final MessageSender messages = new MessageSender();
    private final NicknameManager nicknames;

    public SetNameCommand(NicknameManager nicknames) {
        this.nicknames = nicknames;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            messages.send(sender, "no-permission",
                    "&cYou do not have permission to use this command.", java.util.Map.of());
            return true;
        }
        if (!player.hasPermission(PERMISSION)) {
            messages.send(player, "no-permission",
                    "&cYou do not have permission to use this command.", java.util.Map.of());
            return true;
        }
        if (args.length != 2) {
            messages.send(player, "customize.nick-usage",
                    "&cUsage: &e/setname <player> <name|reset>", java.util.Map.of());
            return true;
        }
        Player target = resolve(args[0]);
        if (target == null) {
            messages.send(player, "customize.nick-not-found",
                    "&cPlayer not found or offline.", java.util.Map.of());
            return true;
        }
        if (args[1].equalsIgnoreCase("reset")) {
            if (nicknames.clearNickname(target.getUniqueId())) {
                messages.send(player, "customize.nick-admin-reset",
                        "&8[&dNickname&8] &aThe display name of &e{player} &awas reset.",
                        java.util.Map.of("player", target.getName()));
                if (target.isOnline()) {
                    messages.send(target, "customize.nick-target-reset",
                            "&8[&dNickname&8] &aYour display name was reset by an admin.",
                            java.util.Map.of());
                }
            }
            return true;
        }
        if (nicknames.setNickname(target.getUniqueId(), args[1])) {
            messages.send(player, "customize.nick-admin-set",
                    "&8[&dNickname&8] &aThe display name of &e{player} &awas changed to &e{name}&a.",
                    java.util.Map.of("player", target.getName(), "name", args[1].trim()));
            if (target.isOnline()) {
                messages.send(target, "customize.nick-target-set",
                        "&8[&dNickname&8] &aYour display name was changed to &e{name}&a by an admin.",
                        java.util.Map.of("name", args[1].trim()));
            }
        } else {
            messages.send(player, "customize.nick-invalid",
                    "&cThe nickname must be between 1 and 64 characters and cannot be blank.",
                    java.util.Map.of());
        }
        return true;
    }

    private Player resolve(String name) {
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (player.getName().equalsIgnoreCase(name)) {
                return player;
            }
        }
        return null;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            return java.util.stream.Stream.concat(
                    Bukkit.getOnlinePlayers().stream().map(Player::getName),
                    java.util.stream.Stream.of("reset")).toList();
        }
        return List.of();
    }
}