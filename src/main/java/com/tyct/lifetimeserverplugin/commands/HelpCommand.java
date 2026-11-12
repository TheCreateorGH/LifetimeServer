package com.tyct.lifetimeserverplugin.commands;

import com.tyct.lifetimeserverplugin.utils.MessageSender;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;

public final class HelpCommand implements CommandExecutor {
    private final MessageSender messages = new MessageSender();

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length > 0 && args[0].equalsIgnoreCase("admin")) {
            if (!(sender.isOp())) {
                messages.send(sender, "messages.help.admin-only",
                        "&8[&bHelp&8] &cThis help section is only available to operators.");
                return true;
            }
            sendLines(sender, "messages.help.admin");
            return true;
        }

        sendLines(sender, "messages.help.player");
        messages.send(sender, sender.isOp() ? "messages.help.admin-footer-op"
                : "messages.help.admin-footer-player", "");
        messages.send(sender, "messages.help.separator", "&8&m----------------------------------------");
        return true;
    }

    private void sendLines(CommandSender sender, String path) {
        String raw = ((com.tyct.lifetimeserverplugin.LifetimeServer)
                org.bukkit.plugin.java.JavaPlugin.getProvidingPlugin(getClass()))
                .getLanguage().getString(path, "");
        for (String line : raw.split("\\n", -1)) {
            messages.send(sender, line);
        }
    }
}
