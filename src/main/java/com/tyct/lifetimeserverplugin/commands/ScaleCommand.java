package com.tyct.lifetimeserverplugin.commands;

import com.tyct.lifetimeserverplugin.manager.ScaleManager;
import com.tyct.lifetimeserverplugin.utils.MessageSender;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.Map;

public final class ScaleCommand implements CommandExecutor {
    private final ScaleManager scaleManager;
    private final MessageSender messages = new MessageSender();

    public ScaleCommand(ScaleManager scaleManager) {
        this.scaleManager = scaleManager;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            messages.send(sender, "scale.player-only", "&cOnly players can use this command.");
            return true;
        }

        if (args.length == 0) {
            double scale = scaleManager.getScale(player.getUniqueId());
            messages.send(player, "scale.current",
                    "&8[&dScale&8] &7Your current scale is &e{scale}&7.",
                    Map.of("scale", format(scale)));
            messages.send(player, "scale.usage", "&8[&dScale&8] &7Usage: &e/scale <0.1-16>");
            return true;
        }

        if (args.length != 1) {
            messages.send(player, "scale.usage", "&8[&dScale&8] &7Usage: &e/scale <0.1-16>");
            return true;
        }

        final double scale;
        try {
            scale = Double.parseDouble(args[0]);
        } catch (NumberFormatException exception) {
            messages.send(player, "scale.invalid", "&8[&dScale&8] &cScale must be between &e0.1 &cand &e16&c.");
            return true;
        }

        if (!Double.isFinite(scale) || scale < 0.1 || scale > 16) {
            messages.send(player, "scale.invalid", "&8[&dScale&8] &cScale must be between &e0.1 &cand &e16&c.");
            return true;
        }

        scaleManager.setScale(player, scale);
        messages.send(player, "scale.success",
                "&8[&dScale&8] &aYour size is now &e{scale}&a. &7Walk speed and jump height were scaled proportionally.",
                Map.of("scale", format(scale)));
        return true;
    }

    private String format(double value) {
        return Double.toString(value);
    }
}
