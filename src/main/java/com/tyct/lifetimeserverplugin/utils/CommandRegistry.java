package com.tyct.lifetimeserverplugin.utils;

import java.util.ArrayList;
import java.util.List;

import org.bukkit.command.PluginCommand;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.TabCompleter;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * Fluent registry for Bukkit commands.
 *
 * <p>Registering a command is now a single call instead of the previous
 * {@code if (getCommand("name") != null) {...}} boilerplate. Commands whose
 * executor also implements {@link TabCompleter} are wired for both roles
 * automatically; pass an explicit tab completer otherwise.</p>
 */
public final class CommandRegistry {
    private final JavaPlugin plugin;
    private final List<Registration> registrations = new ArrayList<>();

    private CommandRegistry(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    public static CommandRegistry forPlugin(JavaPlugin plugin) {
        return new CommandRegistry(plugin);
    }

    /**
     * Registers a command name. If {@code executor} is also a
     * {@link TabCompleter}, it is used for tab completion as well.
     */
    public CommandRegistry command(String name, CommandExecutor executor) {
        TabCompleter tabCompleter = executor instanceof TabCompleter tc ? tc : null;
        return command(name, executor, tabCompleter);
    }

    public CommandRegistry command(String name, CommandExecutor executor, TabCompleter tabCompleter) {
        registrations.add(new Registration(name, executor, tabCompleter));
        return this;
    }

    public void apply() {
        for (Registration registration : registrations) {
            org.bukkit.command.Command command = plugin.getCommand(registration.name);
            if (!(command instanceof PluginCommand pluginCommand)) {
                continue;
            }
            pluginCommand.setExecutor(registration.executor);
            if (registration.tabCompleter != null) {
                pluginCommand.setTabCompleter(registration.tabCompleter);
            }
        }
    }

    private record Registration(String name, CommandExecutor executor, TabCompleter tabCompleter) {}
}
