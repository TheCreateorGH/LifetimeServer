package com.tyct.lifetimeserverplugin.utils;

import com.tyct.lifetimeserverplugin.LifetimeServer;

import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.plugin.java.JavaPlugin;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;

public class MessageSender {
    private final JavaPlugin plugin = JavaPlugin.getProvidingPlugin(getClass());

    private static final Pattern PLACEHOLDER_PATTERN = Pattern.compile("\\{([^}]+)}");

    private FileConfiguration language() {
        return ((LifetimeServer) plugin).getLanguage();
    }

    public synchronized void send(CommandSender target, String string) {
        target.sendMessage(LegacyComponentSerializer.legacyAmpersand().deserialize(string));
    }

    public synchronized void send(CommandSender target, String path, String fallback) {
        String rawMessage = language().getString(path, fallback);
        target.sendMessage(LegacyComponentSerializer.legacyAmpersand().deserialize(rawMessage));
    };

    public synchronized void send(CommandSender target, String path, String fallback, Map<String, String> placeholders) {
        String rawMessage = language().getString(path, fallback);

        if (placeholders != null && rawMessage != null) {
            Matcher matcher = PLACEHOLDER_PATTERN.matcher(rawMessage);
            StringBuilder sb = new StringBuilder();

            while (matcher.find()) {
                String key = matcher.group(1); 
                String fullPlaceholder = "{" + key + "}";
                String replacement = placeholders.getOrDefault(fullPlaceholder, placeholders.get(key));

                if (replacement != null) {
                    matcher.appendReplacement(sb, Matcher.quoteReplacement(replacement));
                } else {
                    matcher.appendReplacement(sb, Matcher.quoteReplacement(matcher.group(0)));
                }
            }
            matcher.appendTail(sb);
            rawMessage = sb.toString();
        }

        target.sendMessage(LegacyComponentSerializer.legacyAmpersand().deserialize(rawMessage));
    };

    public synchronized void broadcast(String string) {
        Bukkit.broadcast(LegacyComponentSerializer.legacyAmpersand().deserialize(string));
    }

    public synchronized void broadcast(String path, String fallback) {
        String rawMessage = language().getString(path, fallback);
        Bukkit.broadcast(LegacyComponentSerializer.legacyAmpersand().deserialize(rawMessage));
    };

    public synchronized void broadcast(String path, String fallback, Map<String, String> placeholders) {
        String rawMessage = language().getString(path, fallback);

        if (placeholders != null && rawMessage != null) {
            Matcher matcher = PLACEHOLDER_PATTERN.matcher(rawMessage);
            StringBuilder sb = new StringBuilder();

            while (matcher.find()) {
                String key = matcher.group(1);
                String fullPlaceholder = "{" + key + "}";
                String replacement = placeholders.getOrDefault(fullPlaceholder, placeholders.get(key));

                if (replacement != null) {
                    matcher.appendReplacement(sb, Matcher.quoteReplacement(replacement));
                } else {
                    matcher.appendReplacement(sb, Matcher.quoteReplacement(matcher.group(0)));
                }
            }
            matcher.appendTail(sb);
            rawMessage = sb.toString();
        }

        Bukkit.broadcast(LegacyComponentSerializer.legacyAmpersand().deserialize(rawMessage));
    }
}
