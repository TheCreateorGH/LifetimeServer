package com.tyct.lifetimeserverplugin.manager;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class NameColors {
    public record Spec(String key, String namedColor, String code) {
    }

    private static final Map<String, Spec> SPECS = new LinkedHashMap<>();
    private static final Map<String, String> ALIASES = Map.ofEntries(
            Map.entry("grey", "gray"),
            Map.entry("purple", "light_purple"),
            Map.entry("orange", "gold"),
            Map.entry("cyan", "dark_aqua"),
            Map.entry("darkblue", "dark_blue"),
            Map.entry("darkgreen", "dark_green"),
            Map.entry("darkaqua", "dark_aqua"),
            Map.entry("darkred", "dark_red"),
            Map.entry("darkpurple", "dark_purple"),
            Map.entry("darkgray", "dark_gray"),
            Map.entry("lightpurple", "light_purple"));

    static {
        register("black", "BLACK", "&0");
        register("dark_blue", "DARK_BLUE", "&1");
        register("dark_green", "DARK_GREEN", "&2");
        register("dark_aqua", "DARK_AQUA", "&3");
        register("dark_red", "DARK_RED", "&4");
        register("dark_purple", "DARK_PURPLE", "&5");
        register("gold", "GOLD", "&6");
        register("gray", "GRAY", "&7");
        register("dark_gray", "DARK_GRAY", "&8");
        register("blue", "BLUE", "&9");
        register("green", "GREEN", "&a");
        register("aqua", "AQUA", "&b");
        register("red", "RED", "&c");
        register("light_purple", "LIGHT_PURPLE", "&d");
        register("yellow", "YELLOW", "&e");
        register("white", "WHITE", "&f");
    }

    private NameColors() {
    }

    public static Spec parse(String input) {
        if (input == null) {
            return null;
        }
        String normalized = input.trim().toLowerCase(Locale.ROOT)
                .replaceAll("[\\s-]+", "_");
        String key = ALIASES.getOrDefault(normalized, normalized);
        return SPECS.get(key);
    }

    public static List<String> keys() {
        return List.copyOf(SPECS.keySet());
    }

    public static String code(String key) {
        Spec spec = SPECS.get(key);
        return spec == null ? "&f" : spec.code();
    }

    private static void register(String key, String namedColor, String code) {
        SPECS.put(key, new Spec(key, namedColor, code));
    }
}