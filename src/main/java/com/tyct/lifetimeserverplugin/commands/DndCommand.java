package com.tyct.lifetimeserverplugin.commands;

import com.tyct.lifetimeserverplugin.manager.DndManager;
import com.tyct.lifetimeserverplugin.manager.DndRules;
import com.tyct.lifetimeserverplugin.utils.MessageSender;
import com.tyct.lifetimeserverplugin.utils.TabPresets;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;

public final class DndCommand implements TabExecutor {
    private final DndManager manager;
    private final MessageSender messages = new MessageSender();

    public DndCommand(DndManager manager) {
        this.manager = manager;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            messages.sendPath(sender, "dnd.player-only");
            return true;
        }
        if (args.length == 0) {
            sendHelp(player);
            return true;
        }

        switch (args[0].toLowerCase(Locale.ROOT)) {
            case "on" -> {
                manager.setEnabled(player, true);
                messages.sendPath(player, "dnd.enabled");
                messages.sendPath(player, "dnd.enabled-info");
            }
            case "off" -> {
                manager.setEnabled(player, false);
                messages.sendPath(player, "dnd.disabled");
            }
            case "status" -> sendStatus(player);
            case "clear" -> {
                manager.clearAliases(player.getUniqueId());
                messages.sendPath(player, "dnd.aliases-cleared");
            }
            case "alias" -> handleAlias(player, args);
            case "aliases" -> {
                if (args.length == 2 && args[1].equalsIgnoreCase("list")) {
                    sendAliases(player, true);
                } else {
                    messages.sendPath(player, "dnd.alias-usage");
                }
            }
            default -> messages.sendPath(player, "dnd.unknown-option");
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(
            CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            return TabPresets.options(args[0], "on", "off", "status", "alias", "aliases", "clear");
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("alias")) {
            return TabPresets.options(args[1], "add", "remove", "list");
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("aliases")) {
            return TabPresets.options(args[1], "list");
        }
        return List.of();
    }

    private void sendHelp(Player player) {
        messages.sendPath(player, "dnd.help");
        messages.sendPath(player, "dnd.alias-help");
    }

    private void sendStatus(Player player) {
        UUID playerId = player.getUniqueId();
        if (manager.isEnabled(playerId)) {
            messages.sendPath(player, "dnd.status-enabled");
            sendAliases(player, false);
        } else {
            messages.sendPath(player, "dnd.status-disabled");
        }
    }

    private void sendAliases(Player player, boolean emptyUsesListMessage) {
        List<String> aliases = manager.aliases(player.getUniqueId());
        if (aliases.isEmpty()) {
            messages.sendPath(player,
                    emptyUsesListMessage ? "dnd.aliases-empty" : "dnd.aliases-none");
            return;
        }
        messages.send(player, "dnd.aliases-list", "&8[&6DND&8] &7Aliases: &f{aliases}",
                Map.of("aliases", String.join(", ", aliases)));
    }

    private void handleAlias(Player player, String[] args) {
        if (args.length < 2) {
            messages.sendPath(player, "dnd.alias-usage");
            return;
        }
        switch (args[1].toLowerCase(Locale.ROOT)) {
            case "list" -> {
                if (args.length != 2) {
                    messages.sendPath(player, "dnd.alias-usage");
                    return;
                }
                sendAliases(player, true);
            }
            case "add" -> {
                if (args.length < 3) {
                    messages.sendPath(player, "dnd.alias-add-usage");
                    return;
                }
                String alias = String.join(" ", java.util.Arrays.copyOfRange(args, 2, args.length));
                DndRules.AliasValidation result = manager.addAlias(player.getUniqueId(), alias);
                switch (result) {
                    case VALID -> messages.send(player, "dnd.alias-added",
                            "&8[&6DND&8] &aAdded &e{name} &aas a DND alias.",
                            Map.of("name", alias));
                    case EMPTY -> messages.sendPath(player, "dnd.alias-invalid");
                    case TOO_LONG -> messages.send(player, "dnd.alias-too-long",
                            "&8[&6DND&8] &cAliases may contain at most {maximum} characters.",
                            Map.of("maximum", Integer.toString(DndRules.MAX_ALIAS_LENGTH)));
                    case LIMIT_REACHED -> messages.send(player, "dnd.alias-limit",
                            "&8[&6DND&8] &cYou can have at most {maximum} aliases.",
                            Map.of("maximum", Integer.toString(DndRules.MAX_ALIASES)));
                    case DUPLICATE -> messages.sendPath(player, "dnd.alias-duplicate");
                }
            }
            case "remove" -> {
                if (args.length < 3) {
                    messages.sendPath(player, "dnd.alias-remove-usage");
                    return;
                }
                String alias = String.join(" ", java.util.Arrays.copyOfRange(args, 2, args.length));
                if (manager.removeAlias(player.getUniqueId(), alias)) {
                    messages.send(player, "dnd.alias-removed",
                            "&8[&6DND&8] &aRemoved &e{name} &afrom your DND aliases.",
                            Map.of("name", alias));
                } else {
                    messages.send(player, "dnd.alias-not-found",
                            "&8[&6DND&8] &cThat alias is not in your DND list.",
                            Map.of());
                }
            }
            default -> messages.sendPath(player, "dnd.alias-usage");
        }
    }
}
