package com.tyct.lifetimeserverplugin.commands;

import java.util.Map;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;

import com.tyct.lifetimeserverplugin.utils.MessageSender;

public class HelpCommand implements CommandExecutor {

    private final MessageSender ms = new MessageSender();

    private static final Map<String, String> helpDesc = Map.ofEntries(
            Map.entry("/help", "Displays the Help Page"),
            Map.entry("/freeze", "Freezes a Player"),
            Map.entry("/lockserver", "Locks the Server, so noone can join (except bypass)")
        );

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        for (Map.Entry<String, String> entry : helpDesc.entrySet()) {
            String cmd = entry.getKey();
            String desc = entry.getValue();

            ms.send(sender, "&e" + cmd + "&f - " + desc);
        }
        
        return true;
    }
}
