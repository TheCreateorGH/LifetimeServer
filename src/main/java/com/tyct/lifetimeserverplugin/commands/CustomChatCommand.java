package com.tyct.lifetimeserverplugin.commands;

import java.util.List;

import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;

import com.tyct.lifetimeserverplugin.manager.CustomChatManager;

public final class CustomChatCommand implements CommandExecutor, TabCompleter {
    private final CustomChatManager manager;

    public CustomChatCommand(CustomChatManager manager) {
        this.manager = manager;
    }

    @Override
    public boolean onCommand(
            CommandSender sender, Command command, String label, String[] args) {
        return manager.executeCommand(sender, command, label, args);
    }

    @Override
    public List<String> onTabComplete(
            CommandSender sender, Command command, String alias, String[] args) {
        return manager.completeCommand(sender, command, alias, args);
    }
}
