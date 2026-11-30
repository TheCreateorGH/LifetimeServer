package com.tyct.lifetimeserverplugin.commands;

import com.tyct.lifetimeserverplugin.manager.FindBlockManager;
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

public final class FindBlockCommand implements TabExecutor {
    private final FindBlockManager manager;
    private final MessageSender messages = new MessageSender();

    public FindBlockCommand(FindBlockManager manager) {
        this.manager = manager;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            messages.sendPath(sender, "findblock.player-only");
            return true;
        }
        if (args.length != 2) {
            messages.sendPath(sender, "findblock.usage");
            return true;
        }

        int radius;
        try {
            radius = Integer.parseInt(args[0]);
        } catch (NumberFormatException exception) {
            messages.sendPath(sender, "findblock.usage");
            return true;
        }
        if (radius < 1) {
            messages.sendPath(sender, "findblock.radius-minimum");
            return true;
        }
        if (radius > FindBlockManager.MAX_RADIUS) {
            messages.send(sender, "findblock.radius-maximum",
                    "&cThe maximum radius is {maximum} blocks.",
                    Map.of("maximum", Integer.toString(FindBlockManager.MAX_RADIUS)));
            return true;
        }

        Material material = Material.matchMaterial(args[1]);
        if (material == null || !material.isBlock() || material.isAir()) {
            messages.send(sender, "findblock.unknown-block",
                    "&cUnknown block type: &f{block}",
                    Map.of("block", args[1]));
            return true;
        }
        manager.search(player, radius, material);
        return true;
    }

    @Override
    public List<String> onTabComplete(
            CommandSender sender, Command command, String alias, String[] args) {
        if (args.length != 2) {
            return List.of();
        }
        List<String> blocks = Arrays.stream(Material.values())
                .filter(Material::isBlock)
                .filter(material -> !material.isAir() && !material.isLegacy())
                .map(material -> material.name().toLowerCase(Locale.ROOT))
                .toList();
        return TabPresets.matching(args[1], blocks);
    }
}
