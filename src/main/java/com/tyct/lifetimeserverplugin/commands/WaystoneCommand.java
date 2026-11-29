package com.tyct.lifetimeserverplugin.commands;

import com.tyct.lifetimeserverplugin.customitems.CustomItemsManager;
import java.util.List;
import java.util.UUID;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

public final class WaystoneCommand implements CommandExecutor, TabCompleter {
    private final CustomItemsManager customItems;

    public WaystoneCommand(CustomItemsManager customItems) {
        this.customItems = customItems;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("&cOnly players can use waystones.");
            return true;
        }
        if (args.length == 0) {
            customItems.sendPlayerWaystoneUsage(player);
            return true;
        }
        if (args[0].equalsIgnoreCase("teleport")) {
            customItems.teleportWithHeldWaystone(player);
            return true;
        }
        if (args[0].equalsIgnoreCase("reset")) {
            if (!player.hasPermission("lts.waystone.admin")) {
                customItems.sendWaystoneNoResetPermission(player);
                return true;
            }
            if (args.length != 2) {
                customItems.sendWaystoneResetUsage(player);
                return true;
            }
            try {
                UUID id = UUID.fromString(args[1]);
                customItems.resetWaystone(player, id);
            } catch (IllegalArgumentException exception) {
                customItems.sendWaystoneResetUsage(player);
            }
            return true;
        }
        customItems.sendPlayerWaystoneUsage(player);
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            return List.of("teleport", "reset").stream()
                    .filter(value -> value.startsWith(args[0].toLowerCase()))
                    .toList();
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("reset")) {
            return customItems.waystoneIds().stream().map(UUID::toString).toList();
        }
        return List.of();
    }
}
