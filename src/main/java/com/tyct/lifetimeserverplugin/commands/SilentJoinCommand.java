package com.tyct.lifetimeserverplugin.commands;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.ConsoleCommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.Nullable;

import com.tyct.lifetimeserverplugin.utils.MessageSender;

public class SilentJoinCommand implements CommandExecutor, TabCompleter {

    private final JavaPlugin plugin = JavaPlugin.getProvidingPlugin(getClass());
    private final MessageSender ms = new MessageSender();

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String [] args) {
        if (!(sender instanceof ConsoleCommandSender)) {
            ms.send(sender, "messages.silent-join.console-only",
                "(fb) &cThis command can only be used from the console.");
            return true;
        }

        if (args.length != 1) {
            return false;
        }

        OfflinePlayer player = Bukkit.getOfflinePlayer(args[0]);
        String playerName = player.getName() == null ? args[0] : player.getName();

        plugin.getConfig().set("silent_join." + player.getUniqueId(), true);
        plugin.saveConfig();

        ms.send(sender, "messages.silent-join.success",
            "(fb) &aThe next join message for &f{player} &awill be suppressed.",
            Map.of("player", playerName));
        return true;
    }

    @Override
    public @Nullable List<String> onTabComplete(CommandSender sender, Command command, String label, String [] args) {
        if (args.length != 1) {
            return List.of();
        }

        List<String> completions = new ArrayList<>();
        for (Player player : Bukkit.getOnlinePlayers()) {
            completions.add(player.getName());
        }
        return completions;
    }
    
}
