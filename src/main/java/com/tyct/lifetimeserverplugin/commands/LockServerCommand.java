package com.tyct.lifetimeserverplugin.commands;


import com.tyct.lifetimeserverplugin.manager.ServerLockManager;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;

public class LockServerCommand implements CommandExecutor {

    private final ServerLockManager lockManager;

    public LockServerCommand(ServerLockManager lockManager) {
        this.lockManager = lockManager;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("lts.lockserver")) {
            sender.sendMessage(Component.text("You do not have permission to use this command.", NamedTextColor.RED));
            return true;
        }

        lockManager.toggleLock();
        boolean isLocked = lockManager.isLocked();

        if (isLocked) {
            sender.sendMessage(Component.text("Server has been locked! Only players with bypass permissions can join.", NamedTextColor.RED));
        } else {
            sender.sendMessage(Component.text("Server has been unlocked! All players can join normally.", NamedTextColor.GREEN));
        }

        return true;
    }
}