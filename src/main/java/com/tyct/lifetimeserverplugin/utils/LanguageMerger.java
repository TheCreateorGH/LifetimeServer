package com.tyct.lifetimeserverplugin.utils;

import java.io.StringReader;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;

public final class LanguageMerger {
    private static final Pattern VERSION_LINE = Pattern.compile("(?m)^version:[ \\t]*(\\d+)[ \\t]*\r?$");
    private static final Pattern KEY_LINE = Pattern.compile("^[^:]*:[ \\t]*(.*)$");

    private LanguageMerger() {
    }

    public record MergeResult(String text, int addedKeys) {
    }

    public static int version(String yamlText) {
        FileConfiguration configuration = YamlConfiguration.loadConfiguration(new StringReader(yamlText));
        return configuration == null ? 0 : configuration.getInt("version", 0);
    }

    public static MergeResult merge(String bundledText, String currentText, int targetVersion) {
        if (targetVersion <= 0) {
            return null;
        }
        FileConfiguration bundled = YamlConfiguration.loadConfiguration(new StringReader(bundledText));
        FileConfiguration current = YamlConfiguration.loadConfiguration(new StringReader(currentText));
        if (current.getInt("version", 0) >= targetVersion) {
            return null;
        }
        Set<String> existing = new HashSet<>(current.getKeys(false));
        List<String> missing = new ArrayList<>();
        for (String key : bundled.getKeys(false)) {
            if (!key.equals("version") && !existing.contains(key)) {
                missing.add(key);
            }
        }
        String result = stampVersion(currentText, targetVersion);
        List<String> blocks = new ArrayList<>();
        for (String key : missing) {
            String block = extractTopLevelBlock(bundledText, key);
            if (block == null || block.isEmpty()) {
                continue;
            }
            blocks.add(block);
        }
        if (!blocks.isEmpty()) {
            if (!result.endsWith("\n")) {
                result += "\n";
            }
            result += "\n" + String.join("\n\n", blocks) + "\n";
        }
        if (!isValidMerge(currentText, result, missing)) {
            return null;
        }
        return new MergeResult(result, blocks.size());
    }

    private static String stampVersion(String text, int targetVersion) {
        Matcher matcher = VERSION_LINE.matcher(text);
        if (matcher.find()) {
            return text.substring(0, matcher.start(1)) + targetVersion + text.substring(matcher.end(1));
        }
        return "version: " + targetVersion + "\n" + text;
    }

    private static boolean isValidMerge(String currentText, String merged, List<String> missing) {
        FileConfiguration current = YamlConfiguration.loadConfiguration(new StringReader(currentText));
        FileConfiguration check = YamlConfiguration.loadConfiguration(new StringReader(merged));
        if (check == null) {
            return false;
        }
        for (String key : current.getKeys(false)) {
            if (!check.contains(key)) {
                return false;
            }
        }
        for (String key : missing) {
            if (!check.contains(key)) {
                return false;
            }
        }
        return true;
    }

    private static String extractTopLevelBlock(String text, String key) {
        String[] lines = text.split("\r?\n", -1);
        Pattern keyLine = Pattern.compile("^" + Pattern.quote(key) + ":[ \\t]*(.*)$");
        int start = -1;
        for (int i = 0; i < lines.length; i++) {
            if (keyLine.matcher(lines[i]).find()) {
                start = i;
                break;
            }
        }
        if (start < 0) {
            return null;
        }
        StringBuilder block = new StringBuilder(lines[start]);
        for (int i = start + 1; i < lines.length; i++) {
            if (isTopLevelKeyLine(lines[i])) {
                break;
            }
            block.append('\n').append(lines[i]);
        }
        String blockText = block.toString();
        while (blockText.endsWith("\n\n")) {
            blockText = blockText.substring(0, blockText.length() - 1);
        }
        return blockText;
    }

    private static boolean isTopLevelKeyLine(String line) {
        if (line.isEmpty()) {
            return false;
        }
        char first = line.charAt(0);
        if (first == ' ' || first == '\t' || first == '#' || first == '-' || first == '.' || first == '%') {
            return false;
        }
        return KEY_LINE.matcher(line).find();
    }
}