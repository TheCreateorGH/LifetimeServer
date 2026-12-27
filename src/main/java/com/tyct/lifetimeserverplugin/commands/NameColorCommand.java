package com.tyct.lifetimeserverplugin.commands;

import com.tyct.lifetimeserverplugin.manager.NameColorManager;
import com.tyct.lifetimeserverplugin.manager.NameColorMenu;
import com.tyct.lifetimeserverplugin.utils.MessageSender;
import com.tyct.lifetimeserverplugin.utils.TabPresets;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public final class NameColorCommand implements TabExecutor {
    private static final String PERMISSION = "lts.name-color.admin";
    private final MessageSender messages = new MessageSender();
    private final NameColorManager colors;
    private final NameColorMenu menu;

    public NameColorCommand(NameColorManager colors, NameColorMenu menu) {
        this.colors = colors;
        this.menu = menu;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            messages.send(sender, "no-permission",
                    "&cYou do not have permission to use this command.", Map.of());
            return true;
        }
        if (args.length == 0) {
            menu.open(player);
            return true;
        }
        if (args.length == 1) {
            Player target = resolve(args[0]);
            if (target != null && player.hasPermission(PERMISSION)) {
                showColor(player, target);
            } else {
                menu.open(player);
            }
            return true;
        }
        if (!player.hasPermission(PERMISSION)) {
            messages.send(player, "customize.color-admin-no-permission",
                    "&cYou do not have permission to manage other players' name colors.",
                    Map.of());
            return true;
        }
        Player target = resolve(args[0]);
        if (target == null) {
            messages.send(player, "customize.nick-not-found",
                    "&cPlayer not found or offline.", Map.of());
            return true;
        }
        if (args[1].equalsIgnoreCase("reset")) {
            if (colors.resetColor(target.getUniqueId())) {
                messages.send(player, "customize.color-admin-reset",
                        "&8[&dName&8] &aThe name color of &e{player} &ahas been reset.",
                        Map.of("player", target.getName()));
                if (target.isOnline()) {
                    messages.send(target, "customize.color-target-reset",
                            "&8[&dName&8] &aYour name color has been reset by an admin.",
                            Map.of());
                }
            }
            return true;
        }
        var option = NameColorManager.parseColor(args[1]);
        if (option == null) {
            messages.send(player, "customize.color-invalid",
                    "&cThat is not a valid name color. Use one of: &f"
                            + String.join(", ", NameColorManager.keys()) + "&c.",
                    Map.of());
            return true;
        }
        if (colors.setColor(target.getUniqueId(), option.key())) {
            messages.send(player, "customize.color-admin-set",
                    "&8[&dName&8] &aThe name color of &e{player} &awas updated.",
                    Map.of("player", target.getName()));
            if (target.isOnline()) {
                messages.send(target, "customize.color-target-updated",
                        "&8[&dName&8] &aYour name color has been updated.", Map.of());
            }
        }
        return true;
    }

    private void showColor(Player sender, Player target) {
        messages.send(sender, "customize.color-target-current",
                "&8[&dName&8] &7{player}&7's name color is &f{name}&7.",
                Map.of("player", target.getName(),
                        "name", colors.getOption(target.getUniqueId()).key()));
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
        if (!(sender instanceof Player player)) {
            return List.of();
        }
        if (args.length == 1) {
            List<String> options = new ArrayList<>(TabPresets.options(args[0], "reset"));
            options.addAll(NameColorManager.keys());
            if (player.hasPermission(PERMISSION)) {
                options.addAll(TabPresets.onlinePlayers(args[0]));
            }
            return options;
        }
        if (args.length == 2 && player.hasPermission(PERMISSION)) {
            return NameColorManager.keys();
        }
        return List.of();
    }
}