package com.tyct.lifetimeserverplugin.utils;

import org.bukkit.Bukkit;

import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Locale;

public final class TabPresets {
    private TabPresets() {
    }

    public static List<String> options(String input, String... options) {
        return matching(input, Arrays.asList(options));
    }

    public static List<String> matching(String input, Collection<String> values) {
        String prefix = input == null ? "" : input.toLowerCase(Locale.ROOT);
        return values.stream()
                .filter(value -> value != null
                        && value.toLowerCase(Locale.ROOT).startsWith(prefix))
                .toList();
    }

    public static List<String> onlinePlayers(String input) {
        return matching(input, Bukkit.getOnlinePlayers().stream()
                .map(player -> player.getName())
                .toList());
    }

    public static List<String> onlinePlayers() {
        return onlinePlayers("");
    }
}
