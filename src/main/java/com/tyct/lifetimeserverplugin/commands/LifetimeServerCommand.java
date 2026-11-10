package com.tyct.lifetimeserverplugin.commands;

import java.util.List;

import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;

import com.tyct.lifetimeserverplugin.LifetimeServer;
import com.tyct.lifetimeserverplugin.utils.MessageSender;

public final class LifetimeServerCommand implements CommandExecutor, TabCompleter {
    private static final String RELOAD_PERMISSION = "lts.reload";

    private final LifetimeServer plugin;
    private final MessageSender messages = new MessageSender();

    public LifetimeServerCommand(LifetimeServer plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(
            CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0 || args[0].equalsIgnoreCase("help")) {
            messages.send(sender, "messages.lts.help", "&e/lts reload &f- Reload LifetimeServer configuration");
            return true;
        }

        if (args[0].equalsIgnoreCase("reload")) {
            if (!sender.hasPermission(RELOAD_PERMISSION)) {
                messages.send(sender, "messages.no-permission", "&cYou do not have permission to use this command.");
                return true;
            }

            plugin.reloadPlugin();
            messages.send(sender, "messages.lts.reload", "&aLifetimeServer configuration reloaded.");
            return true;
        }

        messages.send(sender, "messages.lts.usage", "&cUsage: /lts [help|reload]");
        return true;
    }

    @Override
    public List<String> onTabComplete(
            CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            return List.of("help", "reload").stream()
                    .filter(option -> option.startsWith(args[0].toLowerCase()))
                    .toList();
        }
        return List.of();
    }
}
