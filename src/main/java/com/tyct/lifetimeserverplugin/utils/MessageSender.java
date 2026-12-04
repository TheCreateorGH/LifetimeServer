package com.tyct.lifetimeserverplugin.utils;

import com.tyct.lifetimeserverplugin.LifetimeServer;
import java.io.File;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import net.kyori.adventure.translation.GlobalTranslator;
import net.kyori.adventure.translation.Translator;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

public class MessageSender {
    private static final Pattern PLACEHOLDER_PATTERN = Pattern.compile("\\{([^{}]+)}");
    private static final LegacyComponentSerializer LEGACY = LegacyComponentSerializer.legacyAmpersand();

    private final LifetimeServer plugin;
    private final TranslationSource source;
    private final Map<String, Locale> locales = new LinkedHashMap<>();
    private final Map<Locale, Map<String, String>> translations = new HashMap<>();
    private String defaultLanguage = "en";

    public MessageSender() {
        this((LifetimeServer) JavaPlugin.getProvidingPlugin(MessageSender.class));
    }

    public MessageSender(LifetimeServer plugin) {
        this.plugin = plugin;
        this.source = new TranslationSource();
    }

    public synchronized void reload() {
        if (GlobalTranslator.translator().sources().iterator().hasNext()) {
            GlobalTranslator.translator().removeSource(source);
        }
        locales.clear();
        translations.clear();

        File directory = new File(plugin.getDataFolder(), "lang");
        if (!directory.exists() && !directory.mkdirs()) {
            plugin.getLogger().warning("Could not create language directory.");
        }
        File[] files = directory.listFiles((ignored, name) -> name.endsWith(".yml"));
        if (files != null) {
            for (File file : files) {
                String language = file.getName().substring(0, file.getName().length() - 4);
                Locale locale = parseLocale(language);
                if (locale == null) {
                    plugin.getLogger().warning("Ignoring invalid language file: " + file.getName());
                    continue;
                }
                locales.put(language.toLowerCase(Locale.ROOT), locale);
                translations.put(locale, flatten(YamlConfiguration.loadConfiguration(file)));
            }
        }
        if (locales.isEmpty()) {
            locales.put("en", Locale.ENGLISH);
            translations.put(Locale.ENGLISH, Map.of());
        }
        defaultLanguage = plugin.getConfig().getString("language.default", "en")
                .toLowerCase(Locale.ROOT);
        if (!locales.containsKey(defaultLanguage)) {
            defaultLanguage = locales.keySet().iterator().next();
        }
        source.reload();
        GlobalTranslator.translator().addSource(source);
    }

    public List<String> languages() {
        List<String> cached = List.copyOf(locales.keySet());
        if (!cached.isEmpty()) {
            return cached;
        }
        return discoverLanguages();
    }

    public boolean setLanguage(Player player, String language) {
        String normalized = language.toLowerCase(Locale.ROOT);
        if (!languages().contains(normalized)) {
            return false;
        }
        plugin.getConfig().set("language.players." + player.getUniqueId(), normalized);
        plugin.saveConfig();
        return true;
    }

    public void send(CommandSender target, String string) {
        target.sendMessage(LEGACY.deserialize(string));
    }

    public void sendLanguageEntries(CommandSender target, String namespace) {
        MessageSender shared = plugin.getMessageSender();
        if (shared != null && shared != this) {
            shared.sendLanguageEntries(target, namespace);
            return;
        }

        String language = defaultLanguage;
        if (target instanceof Player player) {
            language = plugin.getConfig().getString(
                    "language.players." + player.getUniqueId(), defaultLanguage);
        }
        language = language.toLowerCase(Locale.ROOT);

        File languageFile = new File(plugin.getDataFolder(), "lang/" + language + ".yml");
        if (!languageFile.isFile()) {
            languageFile = new File(plugin.getDataFolder(), "lang/" + defaultLanguage + ".yml");
        }
        if (!languageFile.isFile()) {
            languageFile = new File(plugin.getDataFolder(), "lang/en.yml");
        }

        FileConfiguration configuration = YamlConfiguration.loadConfiguration(languageFile);
        Map<String, String> entries = new TreeMap<>(flatten(configuration));
        for (Map.Entry<String, String> entry : entries.entrySet()) {
            if (!entry.getKey().startsWith(namespace + ".")) {
                continue;
            }
            target.sendMessage(LEGACY.deserialize(
                    entry.getKey() + ": " + replacePlaceholdersWithVariable(entry.getValue())));
        }
    }

    public void send(CommandSender target, String path, String fallback) {
        send(target, path, fallback, Map.of());
    }

    public void sendPath(CommandSender target, String path) {
        send(target, path, null, Map.of());
    }

    public void send(
            CommandSender target, String path, String fallback, Map<String, String> placeholders) {
        target.sendMessage(render(path, fallback, placeholders, target));
    }

    public void broadcast(String string) {
        Bukkit.getConsoleSender().sendMessage(LEGACY.deserialize(string));
        for (Player player : Bukkit.getOnlinePlayers()) {
            player.sendMessage(translate("broadcast", string, Map.of(), player));
        }
    }

    public void broadcast(String path, String fallback) {
        broadcast(path, fallback, Map.of());
    }

    public void broadcastPath(String path) {
        broadcast(path, null, Map.of());
    }

    public void broadcast(
            String path, String fallback, Map<String, String> placeholders) {
        Bukkit.getConsoleSender().sendMessage(render(path, fallback, placeholders, Bukkit.getConsoleSender()));
        for (Player player : Bukkit.getOnlinePlayers()) {
            player.sendMessage(render(path, fallback, placeholders, player));
        }
    }

    public Component component(
            Player player, String path, String fallback, Map<String, String> placeholders) {
        return render(path, fallback, placeholders, player);
    }

    public Component component(
            Player player, String path, Map<String, String> placeholders) {
        return render(path, null, placeholders, player);
    }

    public Component component(
            CommandSender target, String path, String fallback, Map<String, String> placeholders) {
        return render(path, fallback, placeholders, target);
    }

    private Component render(
            String path, String fallback, Map<String, String> placeholders, CommandSender target) {
        MessageSender shared = plugin.getMessageSender();
        if (shared != null && shared != this) {
            return shared.render(path, fallback, placeholders, target);
        }
        return translate(path, fallback, placeholders, target instanceof Player player ? player : null);
    }

    private Component translate(
            String path, String fallback, Map<String, String> placeholders, Player player) {
        placeholders = placeholders == null ? Map.of() : placeholders;
        fallback = fallback == null ? "" : fallback;
        String translated = raw(path, null, localeFor(player));
        if (translated == null) {
            return LEGACY.deserialize(replacePlaceholders(fallback, placeholders));
        }
        return LEGACY.deserialize(replacePlaceholders(translated, placeholders));
    }

    private String raw(String path, String fallback, Locale locale) {
        String message = translations.getOrDefault(locale, Map.of()).get(path);
        if (message != null) {
            return message;
        }
        message = translations.getOrDefault(parseLocale(defaultLanguage), Map.of()).get(path);
        if (message != null) {
            return message;
        }

        String language = locale == null ? defaultLanguage : locale.toLanguageTag();
        language = language.toLowerCase(Locale.ROOT).replace('-', '_');
        File languageFile = new File(plugin.getDataFolder(), "lang/" + language + ".yml");
        if (!languageFile.isFile()) {
            languageFile = new File(plugin.getDataFolder(), "lang/" + defaultLanguage + ".yml");
        }
        if (!languageFile.isFile()) {
            languageFile = new File(plugin.getDataFolder(), "lang/en.yml");
        }
        if (languageFile.isFile()) {
            message = YamlConfiguration.loadConfiguration(languageFile).getString(path);
        }
        return message == null ? fallback : message;
    }

    private Locale localeFor(Player player) {
        if (player == null) {
            return parseLocale(defaultLanguage);
        }
        String language = plugin.getConfig().getString(
                "language.players." + player.getUniqueId(), defaultLanguage);
        return locales.getOrDefault(language.toLowerCase(Locale.ROOT), parseLocale(defaultLanguage));
    }

    private Map<String, String> flatten(FileConfiguration configuration) {
        Map<String, String> result = new HashMap<>();
        for (String key : configuration.getKeys(true)) {
            if (!configuration.isConfigurationSection(key)) {
                result.put(key, configuration.getString(key, ""));
            }
        }
        return result;
    }

    private List<String> discoverLanguages() {
        File directory = new File(plugin.getDataFolder(), "lang");
        File[] files = directory.listFiles((ignored, name) -> name.toLowerCase(Locale.ROOT).endsWith(".yml"));
        if (files == null) {
            return List.of();
        }
        List<String> languages = new ArrayList<>();
        for (File file : files) {
            String language = file.getName().substring(0, file.getName().length() - 4)
                    .toLowerCase(Locale.ROOT);
            if (parseLocale(language) != null && !languages.contains(language)) {
                languages.add(language);
            }
        }
        languages.sort(String::compareTo);
        return List.copyOf(languages);
    }

    // private List<String> placeholderNames(String raw) {
    //     List<String> names = new ArrayList<>();
    //     Matcher matcher = PLACEHOLDER_PATTERN.matcher(raw);
    //     while (matcher.find()) {
    //         if (!names.contains(matcher.group(1))) {
    //             names.add(matcher.group(1));
    //         }
    //     }
    //     return names;
    // }

    private String replacePlaceholders(String raw, Map<String, String> placeholders) {
        Matcher matcher = PLACEHOLDER_PATTERN.matcher(raw);
        StringBuffer result = new StringBuffer();
        while (matcher.find()) {
            String name = matcher.group(1);
            String replacement = placeholders.getOrDefault(name,
                    placeholders.getOrDefault("{" + name + "}", matcher.group(0)));
            matcher.appendReplacement(result, Matcher.quoteReplacement(replacement));
        }
        matcher.appendTail(result);
        return result.toString();
    }

    private String replacePlaceholdersWithVariable(String raw) {
        Matcher matcher = PLACEHOLDER_PATTERN.matcher(raw);
        StringBuffer result = new StringBuffer();
        while (matcher.find()) {
            matcher.appendReplacement(result, Matcher.quoteReplacement("VARIABLE"));
        }
        matcher.appendTail(result);
        return result.toString();
    }

    private Locale parseLocale(String language) {
        String normalized = language.replace('_', '-');
        Locale locale = Locale.forLanguageTag(normalized);
        return locale.getLanguage().isEmpty() ? null : locale;
    }

    private final class TranslationSource implements Translator {
        private final Map<String, Map<Locale, MessageFormat>> formats = new HashMap<>();

        void reload() {
            formats.clear();
            for (Map.Entry<Locale, Map<String, String>> localeEntry : translations.entrySet()) {
                for (Map.Entry<String, String> entry : localeEntry.getValue().entrySet()) {
                    String pattern = entry.getValue();
                    Matcher matcher = PLACEHOLDER_PATTERN.matcher(pattern);
                    StringBuffer numbered = new StringBuffer();
                    Map<String, Integer> indexes = new HashMap<>();
                    int[] next = {0};
                    while (matcher.find()) {
                        int index = indexes.computeIfAbsent(
                                matcher.group(1), ignored -> next[0]++);
                        matcher.appendReplacement(numbered, Matcher.quoteReplacement("{" + index + "}"));
                    }
                    matcher.appendTail(numbered);
                    formats.computeIfAbsent(entry.getKey(), ignored -> new HashMap<>())
                            .put(localeEntry.getKey(), new MessageFormat(numbered.toString(), localeEntry.getKey()));
                }
            }
        }

        @Override
        public Key name() {
            return Key.key("lifetimeserver", "language-files");
        }

        @Override
        public MessageFormat translate(String key, Locale locale) {
            Map<Locale, MessageFormat> byLocale = formats.get(key);
            if (byLocale == null) {
                return null;
            }
            MessageFormat format = byLocale.get(locale);
            if (format != null) {
                return (MessageFormat) format.clone();
            }
            return byLocale.get(parseLocale(defaultLanguage));
        }
    }
}
