package com.tyct.lifetimeserverplugin.commands;

import com.tyct.lifetimeserverplugin.manager.DndManager;
import com.tyct.lifetimeserverplugin.utils.MessageSender;
import com.tyct.lifetimeserverplugin.utils.TabPresets;
import java.util.List;
import java.util.Map;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;

public final class DndTestCommand implements TabExecutor {
    private static final String PERMISSION = "lts.dnd.test";

    private final DndManager manager;
    private final MessageSender messages = new MessageSender();

    public DndTestCommand(DndManager manager) {
        this.manager = manager;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission(PERMISSION)) {
            messages.sendPath(sender, "dnd.test-no-permission");
            return true;
        }
        if (!(sender instanceof Player player)) {
            messages.sendPath(sender, "dnd.player-only");
            return true;
        }
        if (args.length != 1) {
            messages.sendPath(player, "dnd.test-usage");
            return true;
        }

        if (args[0].equalsIgnoreCase("summon")) {
            if (!manager.summonTestEntity(player)) {
                messages.sendPath(player, "dnd.test-exists");
                return true;
            }
            messages.send(player, "dnd.test-summoned",
                    "&8[&6DND&8] &aSpawned test DND armor stand &e{name}&a.",
                    Map.of("name", manager.testEntityName()));
            return true;
        }
        if (args[0].equalsIgnoreCase("remove")) {
            manager.removeTestEntity();
            messages.sendPath(player, "dnd.test-removed");
            return true;
        }

        messages.sendPath(player, "dnd.test-usage");
        return true;
    }

    @Override
    public List<String> onTabComplete(
            CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            return TabPresets.options(args[0], "summon", "remove");
        }
        return List.of();
    }
}
