package com.tyct.lifetimeserverplugin.commands;

import com.tyct.lifetimeserverplugin.manager.NameColorManager;
import com.tyct.lifetimeserverplugin.manager.NicknameManager;
import com.tyct.lifetimeserverplugin.utils.MessageSender;
import com.tyct.lifetimeserverplugin.utils.TabPresets;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class CustomizeCommand implements TabExecutor {
    private static final String NICK_PERMISSION = "lts.nickname.admin";
    private static final String COLOR_PERMISSION = "lts.name-color.admin";
    private final MessageSender messages = new MessageSender();
    private final NicknameManager nicknames;
    private final NameColorManager colors;

    public CustomizeCommand(NicknameManager nicknames, NameColorManager colors) {
        this.nicknames = nicknames;
        this.colors = colors;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            messages.send(sender, "customize.player-only",
                    "&cOnly players can use this command.", Map.of());
            return true;
        }
        if (args.length == 0) {
            messages.send(player, "customize.usage",
                    "&7Usage: &e/customize nick <name|reset> &8| &e/customize color <color|reset> &8| &e/customize color &8(to open the color menu)",
                    Map.of());
            return true;
        }
        switch (args[0].toLowerCase()) {
            case "nick" -> handleNick(player, Arrays.copyOfRange(args, 1, args.length));
            case "color" -> handleColor(player, Arrays.copyOfRange(args, 1, args.length));
            case "help" -> messages.send(player, "customize.help",
                    "&8[&dCustomize&8] &7/customize nick <name|reset> &8| &7/customize nick <player> <name|reset> &8(admin)\n"
                            + "&8[&dCustomize&8] &7/customize color <color|reset> &8| &7/customize color <player> <color|reset> &8(admin)\n"
                            + "&8[&dCustomize&8] &7/customize color &8opens the color menu.",
                    Map.of());
            default -> messages.send(player, "customize.unknown",
                    "&cUnknown option. Use &e/customize nick&c or &e/customize color&c.", Map.of());
        }
        return true;
    }

    private void handleNick(Player player, String[] rest) {
        if (rest.length == 0) {
            String nickname = nicknames.getNickname(player.getUniqueId());
            if (nickname == null) {
                messages.send(player, "customize.nick-current-none",
                        "&8[&dNickname&8] &7You have no nickname; your username is used.", Map.of());
            } else {
                messages.send(player, "customize.nick-current",
                        "&8[&dNickname&8] &7Your nickname is &f{name}&7.",
                        Map.of("name", nickname));
            }
            return;
        }
        if (rest[0].equalsIgnoreCase("reset") && rest.length == 1) {
            if (nicknames.clearNickname(player)) {
                messages.send(player, "customize.nick-none",
                        "&8[&dNickname&8] &aYour display name was reset.", Map.of());
            }
            return;
        }
        if (rest[0].equalsIgnoreCase("set")) {
            if (rest.length < 2) {
                messages.send(player, "customize.nick-usage",
                        "&cUsage: &e/customize nick set <name>", Map.of());
                return;
            }
            setSelf(player, String.join(" ", Arrays.copyOfRange(rest, 1, rest.length)));
            return;
        }
        if (rest.length == 1) {
            if (has(player, NICK_PERMISSION) && resolve(rest[0]) != null) {
                showNickname(player, resolve(rest[0]));
                return;
            }
            setSelf(player, rest[0]);
            return;
        }
        if (rest.length == 2) {
            if (has(player, NICK_PERMISSION) && resolve(rest[0]) != null) {
                handleTargetNickname(player, resolve(rest[0]), rest[1]);
                return;
            }
            setSelf(player, rest[0] + " " + rest[1]);
            return;
        }
        if (has(player, NICK_PERMISSION) && resolve(rest[0]) != null) {
            String name = String.join(" ", Arrays.copyOfRange(rest, 1, rest.length));
            if (rest[1].equalsIgnoreCase("reset") && rest.length == 2) {
                handleTargetNickname(player, resolve(rest[0]), "reset");
            } else {
                handleTargetNickname(player, resolve(rest[0]), name);
            }
            return;
        }
        messages.send(player, "customize.nick-usage",
                "&cUsage: &e/customize nick <name|reset> &8or &e/customize nick <player> <name|reset> &8(admin)",
                Map.of());
    }

    private void handleColor(Player player, String[] rest) {
        if (rest.length == 0) {
            new com.tyct.lifetimeserverplugin.manager.NameColorMenu(colors).open(player);
            return;
        }
        if (rest[0].equalsIgnoreCase("reset") && rest.length == 1) {
            if (colors.resetColor(player)) {
                messages.send(player, "customize.color-reset",
                        "&8[&dName&8] &aYour name color has been reset.", Map.of());
            }
            return;
        }
        if (rest.length == 1) {
            var option = NameColorManager.parseColor(rest[0]);
            if (option != null) {
                applySelfColor(player, option);
                return;
            }
            if (has(player, COLOR_PERMISSION) && resolve(rest[0]) != null) {
                showColor(player, resolve(rest[0]));
                return;
            }
            messages.send(player, "customize.color-invalid",
                    "&cThat is not a valid name color. Use one of: &f"
                            + String.join(", ", NameColorManager.keys()) + "&c.",
                    Map.of());
            return;
        }
        if (rest.length == 2) {
            if (has(player, COLOR_PERMISSION) && resolve(rest[0]) != null) {
                handleTargetColor(player, resolve(rest[0]), rest[1]);
                return;
            }
            messages.send(player, "customize.color-usage",
                    "&cUsage: &e/customize color <color|reset> &8or &e/customize color <player> <color|reset> &8(admin)",
                    Map.of());
            return;
        }
        if (has(player, COLOR_PERMISSION) && resolve(rest[0]) != null) {
            String color = String.join(" ", Arrays.copyOfRange(rest, 1, rest.length));
            handleTargetColor(player, resolve(rest[0]), color);
            return;
        }
        messages.send(player, "customize.color-usage",
                "&cUsage: &e/customize color <color|reset> &8or &e/customize color <player> <color|reset> &8(admin)",
                Map.of());
    }

    private void setSelf(Player player, String nickname) {
        if (nicknames.setNickname(player, nickname)) {
            messages.send(player, "customize.nick-self",
                    "&8[&dNickname&8] &aYour display name was changed to &e{name}&a.",
                    Map.of("name", nickname.trim()));
        } else {
            messages.send(player, "customize.nick-invalid",
                    "&cThe nickname must be between 1 and 64 characters and cannot be blank.",
                    Map.of());
        }
    }

    private void applySelfColor(Player player, NameColorManager.ColorOption option) {
        if (colors.setColor(player, option.key())) {
            messages.send(player, "customize.color-self",
                    "&8[&dName&8] &aYour name color has been updated.", Map.of());
        }
    }

    private void handleTargetNickname(Player sender, Player target, String value) {
        if (!has(sender, NICK_PERMISSION)) {
            messages.send(sender, "customize.nick-admin-no-permission",
                    "&cYou do not have permission to manage other players' nicknames.", Map.of());
            return;
        }
        if (value.equalsIgnoreCase("reset")) {
            if (nicknames.clearNickname(target.getUniqueId())) {
                messages.send(sender, "customize.nick-admin-reset",
                        "&8[&dNickname&8] &aThe display name of &e{player} &awas reset.",
                        Map.of("player", target.getName()));
                if (target.isOnline()) {
                    messages.send(target, "customize.nick-target-reset",
                            "&8[&dNickname&8] &aYour display name was reset by an admin.", Map.of());
                }
            }
            return;
        }
        if (nicknames.setNickname(target.getUniqueId(), value)) {
            messages.send(sender, "customize.nick-admin-set",
                    "&8[&dNickname&8] &aThe display name of &e{player} &awas changed to &e{name}&a.",
                    Map.of("player", target.getName(), "name", value.trim()));
            if (target.isOnline()) {
                messages.send(target, "customize.nick-target-set",
                        "&8[&dNickname&8] &aYour display name was changed to &e{name}&a by an admin.",
                        Map.of("name", value.trim()));
            }
        } else {
            messages.send(sender, "customize.nick-invalid",
                    "&cThe nickname must be between 1 and 64 characters and cannot be blank.",
                    Map.of());
        }
    }

    private void handleTargetColor(Player sender, Player target, String value) {
        if (!has(sender, COLOR_PERMISSION)) {
            messages.send(sender, "customize.color-admin-no-permission",
                    "&cYou do not have permission to manage other players' name colors.", Map.of());
            return;
        }
        if (value.equalsIgnoreCase("reset")) {
            if (colors.resetColor(target.getUniqueId())) {
                messages.send(sender, "customize.color-admin-reset",
                        "&8[&dName&8] &aThe name color of &e{player} &ahas been reset.",
                        Map.of("player", target.getName()));
                if (target.isOnline()) {
                    messages.send(target, "customize.color-target-reset",
                            "&8[&dName&8] &aYour name color has been reset by an admin.", Map.of());
                }
            }
            return;
        }
        var option = NameColorManager.parseColor(value);
        if (option == null) {
            messages.send(sender, "customize.color-invalid",
                    "&cThat is not a valid name color. Use one of: &f"
                            + String.join(", ", NameColorManager.keys()) + "&c.",
                    Map.of());
            return;
        }
        if (colors.setColor(target.getUniqueId(), option.key())) {
            messages.send(sender, "customize.color-admin-set",
                    "&8[&dName&8] &aThe name color of &e{player} &awas updated.",
                    Map.of("player", target.getName()));
            if (target.isOnline()) {
                messages.send(target, "customize.color-target-updated",
                        "&8[&dName&8] &aYour name color has been updated.", Map.of());
            }
        }
    }

    private void showNickname(Player sender, Player target) {
        String nickname = nicknames.getNickname(target.getUniqueId());
        if (nickname == null) {
            messages.send(sender, "customize.nick-target-none",
                    "&8[&dNickname&8] &7{player}&7 has no nickname.",
                    Map.of("player", target.getName()));
        } else {
            messages.send(sender, "customize.nick-target-current",
                    "&8[&dNickname&8] &7{player}&7's nickname is &f{name}&7.",
                    Map.of("player", target.getName(), "name", nickname));
        }
    }

    private void showColor(Player sender, Player target) {
        messages.send(sender, "customize.color-target-current",
                "&8[&dName&8] &7{player}&7's name color is &f{name}&7.",
                Map.of("player", target.getName(),
                        "name", colors.getOption(target.getUniqueId()).key()));
    }

    private boolean has(Player player, String permission) {
        return player.hasPermission(permission);
    }

    private Player resolve(String name) {
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (player.getName().equalsIgnoreCase(name)) {
                return player;
            }
        }
        return null;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (!(sender instanceof Player player)) {
            return List.of();
        }
        if (args.length == 1) {
            return TabPresets.options(args[0], "nick", "color", "help");
        }
        String sub = args[0].toLowerCase();
        if (sub.equals("nick")) {
            if (args.length == 2) {
                List<String> options = new java.util.ArrayList<>(TabPresets.options(args[1], "reset", "set"));
                if (player.hasPermission(NICK_PERMISSION)) {
                    options.addAll(TabPresets.onlinePlayers(args[1]));
                }
                return options;
            }
            if (args.length == 3 && player.hasPermission(NICK_PERMISSION)) {
                return TabPresets.onlinePlayers(args[1]);
            }
            return List.of();
        }
        if (sub.equals("color")) {
            if (args.length == 2) {
                List<String> options = new java.util.ArrayList<>(TabPresets.options(args[1], "reset"));
                options.addAll(NameColorManager.keys());
                if (player.hasPermission(COLOR_PERMISSION)) {
                    options.addAll(TabPresets.onlinePlayers(args[1]));
                }
                return options;
            }
            if (args.length == 3 && player.hasPermission(COLOR_PERMISSION)) {
                return NameColorManager.keys();
            }
        }
        return List.of();
    }
}