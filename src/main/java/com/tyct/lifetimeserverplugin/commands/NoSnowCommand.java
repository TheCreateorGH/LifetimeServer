package com.tyct.lifetimeserverplugin.commands;

import com.tyct.lifetimeserverplugin.manager.NoSnowManager;
import com.tyct.lifetimeserverplugin.utils.MessageSender;
import com.tyct.lifetimeserverplugin.utils.TabPresets;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.bukkit.Material;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;

public final class NoSnowCommand implements TabExecutor {
    private static final String PERMISSION = "lts.nosnow";

    private final NoSnowManager manager;
    private final MessageSender messages = new MessageSender();

    public NoSnowCommand(NoSnowManager manager) {
        this.manager = manager;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission(PERMISSION)) {
            messages.sendPath(sender, "no-permission");
            return true;
        }
        if (args.length == 0) {
            usage(sender);
            return true;
        }

        if (args[0].equalsIgnoreCase("list")) {
            if (args.length != 1) {
                usage(sender);
                return true;
            }
            sendList(sender);
            return true;
        }

        if (!args[0].equalsIgnoreCase("add") && !args[0].equalsIgnoreCase("remove")) {
            usage(sender);
            return true;
        }
        if (args.length > 2 || (args.length == 1 && !(sender instanceof Player))) {
            usage(sender);
            return true;
        }

        Material material = resolveMaterial(sender, args.length == 2 ? args[1] : null);
        if (material == null || material.isAir() || !material.isBlock()) {
            messages.sendPath(sender, "no-snow.invalid-block");
            return true;
        }

        String name = material.name().toLowerCase(Locale.ROOT);
        if (args[0].equalsIgnoreCase("add")) {
            if (manager.add(material)) {
                messages.send(sender, "no-snow.added",
                        "&a{name} was added to the snow-free list.",
                        Map.of("name", name));
            } else {
                messages.send(sender, "no-snow.already-blocked",
                        "&c{name} is already in the snow-free list.",
                        Map.of("name", name));
            }
        } else if (manager.remove(material)) {
            messages.send(sender, "no-snow.removed",
                    "&a{name} was removed from the snow-free list.",
                    Map.of("name", name));
        } else {
            messages.send(sender, "no-snow.not-blocked",
                    "&c{name} is not in the snow-free list.",
                    Map.of("name", name));
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(
            CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
                return TabPresets.options(args[0], "add", "list", "remove");
        }
        if (args.length != 2) {
            return List.of();
        }
        if (args[0].equalsIgnoreCase("add")) {
            List<String> available = Arrays.stream(Material.values())
                    .filter(Material::isBlock)
                    .filter(material -> !material.isAir() && !material.isLegacy())
                    .filter(material -> !manager.isBlocked(material))
                    .map(material -> material.name().toLowerCase(Locale.ROOT))
                    .sorted()
                    .toList();
            return TabPresets.matching(args[1], available);
        }
        if (args[0].equalsIgnoreCase("remove")) {
            List<String> blocked = manager.getAll().stream()
                    .map(material -> material.name().toLowerCase(Locale.ROOT))
                    .sorted()
                    .toList();
            return TabPresets.matching(args[1], blocked);
        }
        return List.of();
    }

    private Material resolveMaterial(CommandSender sender, String input) {
        if (input != null) {
            return Material.matchMaterial(input);
        }
        if (sender instanceof Player player) {
            return player.getInventory().getItemInMainHand().getType();
        }
        return null;
    }

    private void sendList(CommandSender sender) {
        List<String> materials = manager.getAll().stream()
                .map(material -> material.name().toLowerCase(Locale.ROOT))
                .sorted()
                .toList();
        if (materials.isEmpty()) {
            messages.sendPath(sender, "no-snow.list-empty");
            return;
        }
        messages.send(sender, "no-snow.list-header",
                "&eSnow-free blocks (&f{count}&e):",
                Map.of("count", Integer.toString(materials.size())));
        for (String material : materials) {
            messages.send(sender, "no-snow.list-entry", "&7- &f{name}",
                    Map.of("name", material));
        }
    }

    private void usage(CommandSender sender) {
        messages.sendPath(sender, "no-snow.usage");
    }
}
