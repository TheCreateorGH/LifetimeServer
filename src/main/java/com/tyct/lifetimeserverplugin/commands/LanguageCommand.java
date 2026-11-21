package com.tyct.lifetimeserverplugin.commands;

import com.tyct.lifetimeserverplugin.utils.MessageSender;
import com.tyct.lifetimeserverplugin.utils.TabPresets;
import java.util.List;
import java.util.Map;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

public final class LanguageCommand implements CommandExecutor, TabCompleter {
    private final MessageSender messages = new MessageSender();

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            messages.send(sender, "language.player-only",
                    "&cOnly players can change their language.");
            return true;
        }
        if (args.length != 1 || !messages.setLanguage(player, args[0])) {
            messages.send(player, "language.usage",
                    "&cUsage: /lts-lang <language>");
            return true;
        }
        messages.send(player, "language.changed",
                "&aLanguage changed to &e{language}&a.",
                Map.of("language", args[0].toLowerCase()));
        return true;
    }

    @Override
    public List<String> onTabComplete(
            CommandSender sender, Command command, String alias, String[] args) {
        return args.length == 1 ? TabPresets.matching(args[0], messages.languages()) : List.of();
    }
}
