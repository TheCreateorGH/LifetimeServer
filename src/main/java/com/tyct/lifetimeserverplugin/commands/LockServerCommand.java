package com.tyct.lifetimeserverplugin.commands;


import com.tyct.lifetimeserverplugin.manager.ServerLockManager;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import com.tyct.lifetimeserverplugin.utils.MessageSender;

public class LockServerCommand implements CommandExecutor {

    private final ServerLockManager lockManager;
    private final MessageSender messages = new MessageSender();

    public LockServerCommand(ServerLockManager lockManager) {
        this.lockManager = lockManager;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("lts.lockserver")) {
            messages.send(sender, "no-permission",
                    "&cYou do not have permission to use this command.");
            return true;
        }

        if (args.length > 1
                || (args.length == 1
                && !args[0].equalsIgnoreCase("on")
                && !args[0].equalsIgnoreCase("off")
                && !args[0].equalsIgnoreCase("status"))) {
            messages.send(sender, "server-lock.usage",
                    "&7Usage: &e/server-lock <on|off|status>");
            return true;
        }

        if (args.length == 0 || args[0].equalsIgnoreCase("status")) {
            messages.send(sender, lockManager.isLocked()
                    ? "server-lock.status-enabled"
                    : "server-lock.status-disabled",
                    lockManager.isLocked()
                            ? "&7Status: &cenabled&7. Only players with bypass permission can join."
                            : "&7Status: &adisabled&7. All players can join.");
            return true;
        }

        boolean enabled = args[0].equalsIgnoreCase("on");
        lockManager.setLocked(enabled);
        messages.send(sender, enabled
                ? "server-lock.lock-on"
                : "server-lock.lock-off",
                enabled
                        ? "&cServer lock enabled. Only players with bypass permission can join."
                        : "&aServer lock disabled. All players can join.");
        return true;
    }
}
