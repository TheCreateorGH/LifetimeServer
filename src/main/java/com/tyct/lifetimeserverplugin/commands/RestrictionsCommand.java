package com.tyct.lifetimeserverplugin.commands;

import com.tyct.lifetimeserverplugin.manager.RestrictionsManager;
import com.tyct.lifetimeserverplugin.utils.MessageSender;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class RestrictionsCommand implements CommandExecutor, TabCompleter {
    private static final String PERMISSION = "lts.restrictions.admin";
    private static final List<String> MODE_KEYS = List.of(
            "unrestricted", "low", "medium", "high", "isolated", "emergency");
    private final MessageSender messages = new MessageSender();
    private final RestrictionsManager restrictions;

    public RestrictionsCommand(RestrictionsManager restrictions) {
        this.restrictions = restrictions;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission(PERMISSION)) {
            messages.sendPath(sender, "no-permission");
            return true;
        }
        if (args.length == 0) {
            messages.sendPath(sender, "restrictions.prefix");
            messages.sendPath(sender, "restrictions.change-to." + restrictions.mode().key());
            for (RestrictionsManager.Mode mode : RestrictionsManager.Mode.values()) {
                messages.sendPath(sender, "restrictions.level." + mode.key());
            }
            return true;
        }
        if (args.length > 2 || (args.length == 2
                && !args[1].equalsIgnoreCase("silent")
                && !args[1].equalsIgnoreCase("--silent"))) {
            usage(sender);
            return true;
        }
        RestrictionsManager.Mode selected = RestrictionsManager.Mode.parse(args[0]);
        if (selected == null) {
            messages.sendPath(sender, "restrictions.invalid-mode");
            return true;
        }
        restrictions.setMode(selected);
        if (args.length == 1) {
            messages.broadcastPath("restrictions.change-to." + selected.key());
        }
        return true;
    }

    private void usage(CommandSender sender) {
        messages.sendPath(sender, "restrictions.usage");
    }

    @Override
    public List<String> onTabComplete(
            CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
                String prefix = args[0].toLowerCase(Locale.ROOT);
                List<String> completions = new ArrayList<>(MODE_KEYS.size());
                for (String modeKey : MODE_KEYS) {
                    if (modeKey.startsWith(prefix)) {
                        completions.add(modeKey);
                    }
                }
                return completions;
        }
        if (args.length == 2) {
            return List.of("silent", "--silent");
        }
        return List.of();
    }
}
