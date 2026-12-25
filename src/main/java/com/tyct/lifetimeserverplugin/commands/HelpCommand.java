package com.tyct.lifetimeserverplugin.commands;

import com.tyct.lifetimeserverplugin.LifetimeServer;
import com.tyct.lifetimeserverplugin.utils.MessageSender;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;

public final class HelpCommand implements CommandExecutor {
    private final MessageSender messages;

    public HelpCommand(LifetimeServer plugin) {
        this.messages = plugin.getMessageSender();
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length > 0 && args[0].equalsIgnoreCase("admin")) {
            if (!sender.isOp()) {
                messages.send(sender, "help.admin-only",
                        "&8[&bHelp&8] &cDieser Hilfe-Bereich ist nur für Operatoren verfügbar.");
                return true;
            }
            messages.send(sender, "help.admin");
            return true;
        }

        messages.send(sender, "help.player");
        messages.send(sender, sender.isOp() ? "help.admin-footer-op"
                : "help.admin-footer-player", "");
        messages.send(sender, "help.separator", "&8&m----------------------------------------");
        return true;
    }
}
