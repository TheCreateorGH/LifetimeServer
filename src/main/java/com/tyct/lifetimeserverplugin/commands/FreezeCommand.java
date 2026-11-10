package com.tyct.lifetimeserverplugin.commands;

import com.tyct.lifetimeserverplugin.manager.FreezeManager;
import com.tyct.lifetimeserverplugin.utils.MessageSender;

import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;

import java.util.ArrayList;
import java.util.List;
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
            ms.send(target, "messages.freeze.not-found", "(fb) &cPlayer not found or offline.");
            return true;
        }

        UUID uuid = target.getUniqueId();
        if (freezeManager.isFrozen(uuid)) {
            freezeManager.unfreezePlayer(uuid);
            sender.sendMessage(Component.text(target.getName() + " has been unfrozen.", NamedTextColor.GREEN));
        } else {
            freezeManager.freezePlayer(uuid);
            sender.sendMessage(Component.text(target.getName() + " has been frozen.", NamedTextColor.YELLOW));
        }

        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        List<String> completions = new ArrayList<>();

        if (args.length == 1) {
            for (Player player : Bukkit.getOnlinePlayers()) {
                if (player != null) {
                    completions.add(player.getName());
                }
            }
        }

        return completions;
    }
}