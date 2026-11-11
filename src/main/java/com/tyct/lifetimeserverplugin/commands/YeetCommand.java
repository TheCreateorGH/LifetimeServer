package com.tyct.lifetimeserverplugin.commands;

import com.tyct.lifetimeserverplugin.utils.MessageSender;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.List;
import com.tyct.lifetimeserverplugin.utils.TabPresets;

public final class YeetCommand implements CommandExecutor, TabCompleter {
    private final MessageSender messages = new MessageSender();

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            messages.send(sender, "yeet.player-only", "&cOnly players can use this command.");
            return true;
        }
        if (args.length != 1) {
            messages.send(player, "yeet.usage", "&7Usage: /yeet <player>");
            return true;
        }

        Player target = Bukkit.getPlayerExact(args[0]);
        if (target == null) {
            messages.send(player, "yeet.not-found", "&cThat player is not online.");
            return true;
        }

        target.setVelocity(player.getLocation().getDirection().normalize().multiply(2.5));
        return true;
    }

    @Override
    public List<String> onTabComplete(
            CommandSender sender, Command command, String alias, String[] args) {
        if (args.length != 1) {
            return List.of();
        }
        return TabPresets.onlinePlayers(args[0]);
    }
}
