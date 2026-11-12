package com.tyct.lifetimeserverplugin.commands;

import com.tyct.lifetimeserverplugin.manager.FreezeManager;
import com.tyct.lifetimeserverplugin.utils.MessageSender;
import com.tyct.lifetimeserverplugin.utils.TabPresets;

import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class FreezeCommand implements CommandExecutor, TabCompleter {

    private final FreezeManager freezeManager;
    private final MessageSender ms = new MessageSender();

    public FreezeCommand(FreezeManager freezeManager) {
        this.freezeManager = freezeManager;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("lts.freeze")) {
            ms.send(sender, "messages.no-permission", "(fb) &cYou do not have permission to use this command.");
            return true;
        }

        if (args.length < 1) {
            ms.send(sender, "messages.freeze.usage", "(fb) &cUsage: /freeze <player>");
            return true;
        }

        Player target = Bukkit.getPlayer(args[0]);
        if (target == null) {
            ms.send(sender, "messages.freeze.not-found", "&cPlayer not found or offline.");
            return true;
        }

        UUID uuid = target.getUniqueId();
        if (freezeManager.isFrozen(uuid)) {
            freezeManager.unfreezePlayer(uuid);
            ms.send(sender, "messages.freeze.sender-unfrozen",
                    "&a{name} &7can move again.",
                    Map.of("name", target.getName()));
        } else {
            freezeManager.freezePlayer(uuid);
            ms.send(sender, "messages.freeze.sender-frozen",
                    "&c{name} &7has been frozen.",
                    Map.of("name", target.getName()));
        }

        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            return TabPresets.onlinePlayers(args[0]);
        }
        return List.of();
    }
}