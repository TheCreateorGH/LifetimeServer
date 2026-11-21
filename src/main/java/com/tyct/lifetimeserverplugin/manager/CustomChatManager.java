package com.tyct.lifetimeserverplugin.manager;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.io.File;
import java.util.concurrent.ConcurrentHashMap;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

import com.tyct.lifetimeserverplugin.utils.ActionbarHandler;
import com.tyct.lifetimeserverplugin.utils.MessageSender;
import com.tyct.lifetimeserverplugin.LifetimeServer;
import com.tyct.lifetimeserverplugin.manager.ChatArea.ChatArea;
import com.tyct.lifetimeserverplugin.manager.ChatArea.ChatAreaResolver;
import com.tyct.lifetimeserverplugin.manager.ChatArea.ChatHistory;
import com.tyct.lifetimeserverplugin.manager.ChatArea.ChatVisibilityPolicy;

import io.papermc.paper.event.player.AsyncChatEvent;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;

public final class CustomChatManager {
    private static final int ACTIONBAR_PRIORITY = 10;
    private static final String CUSTOM_CHAT_ADMIN_PERMISSION = "lts.customchat.admin";
    private static final String CUSTOM_CHAT_TOGGLE_PERMISSION = "lts.customchat.toggle";

    private final JavaPlugin plugin;
    private final ActionbarHandler actionbarHandler;
    private final MessageSender messages = new MessageSender();
    private final Map<UUID, String> activeAreas = new ConcurrentHashMap<>();
    private final Map<UUID, Boolean> globalVisibility = new ConcurrentHashMap<>();
    private FileConfiguration config;
    private ChatAreaResolver areaResolver;
    private ChatHistory history;
    private BukkitTask refreshTask;
    private BukkitTask indicatorTask;
    private volatile ChatSettings settings = ChatSettings.defaults();

    public CustomChatManager(JavaPlugin plugin, ActionbarHandler actionbarHandler) {
        this.plugin = plugin;
        this.actionbarHandler = actionbarHandler;
        migrateLegacyConfig();
        reloadConfiguration();
        refreshTask = Bukkit.getScheduler().runTaskTimer(plugin, () -> refreshAll(true), 2L, 5L);
        indicatorTask = Bukkit.getScheduler().runTaskTimer(plugin, this::updateIndicators, 20L, 20L);
    }

    public void reloadConfiguration() {
        ((LifetimeServer) plugin).reloadLanguage();
        config = plugin.getConfig();
        validateConfiguration();
        ConfigurationSection customChat = config.getConfigurationSection("customchat");
        areaResolver = new ChatAreaResolver(plugin, customChat == null
                ? null : customChat.getConfigurationSection("areas"),
                value("area-list", ""));
        history = new ChatHistory(intValue("history-size", 20));
        settings = new ChatSettings(
                value("global-trigger", "!%"),
                intValue("maximum-message-length", 256),
                booleanValue("history-enabled", true),
                booleanValue("notifications-enabled", true),
                interceptedCommands());
        activeAreas.clear();
    }

    public void close() {
        if (refreshTask != null) {
            refreshTask.cancel();
        }
        if (indicatorTask != null) {
            indicatorTask.cancel();
        }
        activeAreas.clear();
        history.clear();
    }

    public void onJoin(PlayerJoinEvent event) {
        globalVisibility.put(event.getPlayer().getUniqueId(),
                booleanValue("default-global-visibility", true));
        Bukkit.getScheduler().runTaskLater(plugin, () -> refreshPlayer(event.getPlayer(), true), 2L);
    }

    public void onQuit(PlayerQuitEvent event) {
        UUID id = event.getPlayer().getUniqueId();
        activeAreas.remove(id);
        globalVisibility.remove(id);
        actionbarHandler.clear(event.getPlayer(), ACTIONBAR_PRIORITY);
    }

    public void onChat(AsyncChatEvent event) {
        Player player = event.getPlayer();
        String plainBody = PlainTextComponentSerializer.plainText().serialize(event.message());
        String body = LegacyComponentSerializer.legacyAmpersand().serialize(event.message());
        ChatMessage chatMessage = parseMessage(player, body, plainBody);
        if (chatMessage == null) {
            event.setCancelled(true);
            return;
        }

        ChatArea senderArea = areaResolver.get(activeAreas.get(player.getUniqueId()));
        if (!chatMessage.global() && senderArea != null) {
            event.viewers().removeIf(viewer -> !(viewer instanceof Player target)
                    || !senderArea.id().equals(activeAreas.get(target.getUniqueId())));
        } else if (chatMessage.global()) {
            event.viewers().removeIf(viewer -> !(viewer instanceof Player target)
                    || !canReceiveGlobal(target));
        }

        event.renderer((source, displayName, message, viewer) -> {
            String rendered = format(player, chatMessage.body());
            if (chatMessage.global() && viewer instanceof Player target
                    && activeAreas.containsKey(target.getUniqueId())) {
                rendered = "&7&o" + rendered;
            }
            return legacy(rendered);
        });

        if (!chatMessage.global() && senderArea != null && settings.historyEnabled()) {
            history.add(senderArea.id(), format(player, chatMessage.body()));
        }
    }

    public void onCommandPreprocess(PlayerCommandPreprocessEvent event) {
        String[] parts = tokenizeCommand(event.getMessage());
        if (parts.length < 2 || !settings.interceptedCommands().contains(commandLabel(parts[0]))) {
            return;
        }

        Player target = findOnlinePlayer(parts[1]);
        if (target == null) {
            return;
        }

        String senderArea = activeAreas.get(event.getPlayer().getUniqueId());
        String targetArea = activeAreas.get(target.getUniqueId());
        if (ChatVisibilityPolicy.canSendPrivateMessage(senderArea, targetArea)) {
            return;
        }

        event.setCancelled(true);
        send(event.getPlayer(), "direct-message-denied");
    }

    public boolean executeCommand(
            CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            send(sender, "console-only");
            return true;
        }

        if (args.length == 0) {
            send(player, "help");
            return true;
        }

        switch (args[0].toLowerCase()) {
            case "global" -> handleGlobalCommand(player, args);
            case "status" -> sendStatus(player);
            case "reload" -> {
                if (!checkPermission(player, CUSTOM_CHAT_ADMIN_PERMISSION)) {
                    return true;
                }
                plugin.reloadConfig();
                reloadConfiguration();
                refreshAll(true);
                send(player, "reload");
            }
            case "debug", "info" -> {
                if (checkPermission(player, CUSTOM_CHAT_ADMIN_PERMISSION)) {
                    sendDebug(player);
                }
            }
            case "history" -> handleHistoryCommand(player, args);
            default -> send(player, "help");
        }
        return true;
    }

    public List<String> completeCommand(
            CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            return partial(args[0], List.of("global", "status", "reload", "debug", "info", "history"));
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("global")) {
            return partial(args[1], List.of("on", "off", "status"));
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("history")) {
            return partial(args[1], new ArrayList<>(areaResolver.ids()));
        }
        return Collections.emptyList();
    }

    private void refreshAll(boolean announce) {
        for (Player player : Bukkit.getOnlinePlayers()) {
            refreshPlayer(player, announce);
        }
    }

    private void refreshPlayer(Player player, boolean announce) {
        String oldArea = activeAreas.get(player.getUniqueId());
        ChatArea newArea = areaResolver.find(player.getLocation());
        String newAreaId = newArea == null ? null : newArea.id();
        if (java.util.Objects.equals(oldArea, newAreaId)) {
            return;
        }

        if (oldArea != null) {
            ChatArea old = areaResolver.get(oldArea);
            if (old != null && booleanValue("notifications-enabled", true)) {
                send(player, "left", Map.of("{display}", old.display()));
            }
            if (booleanValue("participant-notices", false)) {
                notifyParticipants(oldArea, player, "participant-left",
                        Map.of("name", player.getName()));
            }
        }

        if (newAreaId == null) {
            activeAreas.remove(player.getUniqueId());
            return;
        }

        activeAreas.put(player.getUniqueId(), newAreaId);
        if (!announce || !booleanValue("notifications-enabled", true)) {
            return;
        }

        send(player, "entered", Map.of("{display}", newArea.display()));
        send(player, "explanation", Map.of("{trigger}",
                value("global-trigger", "!%")));
        if (booleanValue("history-enabled", true)
                && booleanValue("history-on-entry", true)) {
            List<String> lines = history.get(newAreaId);
            if (!lines.isEmpty()) {
                send(player, "history-header", Map.of("{display}", newArea.display()));
                lines.forEach(line -> player.sendMessage(legacy(line)));
            }
        }
        if (booleanValue("participant-notices", false)) {
            notifyParticipants(newAreaId, player, "participant-entered",
                    Map.of("name", player.getName()));
        }
    }

    private void updateIndicators() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            String areaId = activeAreas.get(player.getUniqueId());
            if (areaId == null || !booleanValue("player-count-indicator", true)) {
                actionbarHandler.clear(player, ACTIONBAR_PRIORITY);
                continue;
            }
            long count = activeAreas.values().stream().filter(areaId::equals).count();
            ChatArea area = areaResolver.get(areaId);
            if (area == null) {
                actionbarHandler.clear(player, ACTIONBAR_PRIORITY);
                continue;
            }
            String display = area.display();
            String suffix = count == 1 ? "(1 player)" : "(" + count + " players)";
            actionbarHandler.showComponent(player, messages.component(player,
                    "customchat.indicator",
                    "&7Private chat: &f{display} &8{suffix}",
                    Map.of("display", display, "suffix", suffix)),
                    ACTIONBAR_PRIORITY, Duration.ofSeconds(2), true);
        }
    }

    private void handleGlobalCommand(Player player, String[] args) {
        if (!checkPermission(player, CUSTOM_CHAT_TOGGLE_PERMISSION)) {
            return;
        }

        if (args.length < 2 || args[1].equalsIgnoreCase("status")) {
            send(player, globalVisibility.getOrDefault(player.getUniqueId(), true)
                    ? "global-status-on" : "global-status-off");
            return;
        }
        boolean enabled = args[1].equalsIgnoreCase("on");
        if (!enabled && !args[1].equalsIgnoreCase("off")) {
            send(player, "help");
            return;
        }
        globalVisibility.put(player.getUniqueId(), enabled);
        send(player, enabled ? "global-enabled" : "global-disabled");
    }

    private void sendStatus(Player player) {
        ChatArea area = areaResolver.find(player.getLocation());
        String areaName = area == null ? "none" : area.display();
        long participants = area == null ? 0
                : activeAreas.values().stream().filter(area.id()::equals).count();
        send(player, "status", Map.of(
                "{area}", areaName,
                "{global}", globalVisibility.getOrDefault(player.getUniqueId(), true)
                        ? "enabled" : "disabled",
                "{participants}", String.valueOf(participants)));
    }

    private void handleHistoryCommand(Player player, String[] args) {
        if (!checkPermission(player, CUSTOM_CHAT_ADMIN_PERMISSION)) {
            return;
        }
        if (args.length != 3 || !args[2].equalsIgnoreCase("export")) {
            send(player, "help");
            return;
        }
        List<String> lines = history.get(args[1]);
        if (areaResolver.get(args[1]) == null) {
            send(player, "no-such-area");
            return;
        }
        lines.forEach(line -> plugin.getLogger().info("[CustomChat export "
                + args[1] + "] " + line));
        send(player, "history-exported",
                Map.of("{area}", args[1], "{file}", "server log"));
    }

    private void sendDebug(Player player) {
        Location location = player.getLocation();
        ChatArea selected = areaResolver.find(location);
        send(player, "debug-header");
        send(player, "debug-location", Map.of(
                "{world}", location.getWorld().getName(),
                "{x}", String.valueOf(location.getBlockX()),
                "{y}", String.valueOf(location.getBlockY()),
                "{z}", String.valueOf(location.getBlockZ())));
        send(player, "debug-matches", Map.of("{matches}",
                areaResolver.matchingCount(location) + ""));
        send(player, "debug-selected", Map.of(
                "{area}", selected == null ? "none" : selected.id(),
                "{priority}", selected == null ? "none" : String.valueOf(selected.priority())));
        send(player, "debug-local", Map.of("{local}", activeAreas.getOrDefault(
                player.getUniqueId(), "none")));
        send(player, "debug-global", Map.of("{global}",
                String.valueOf(globalVisibility.getOrDefault(player.getUniqueId(), true))));
        send(player, "debug-history", Map.of("{history}",
                String.valueOf(booleanValue("history-enabled", true))));
        send(player, "debug-notifications", Map.of("{notifications}",
                String.valueOf(booleanValue("notifications-enabled", true))));
    }

    private ChatMessage parseMessage(Player player, String body, String plainBody) {
        ChatSettings current = settings;
        if (body.isBlank()) {
            scheduleMessage(player, "empty-message");
            return null;
        }

        String trigger = current.globalTrigger();
        boolean global = body.startsWith(trigger);
        if (global) {
            body = body.substring(trigger.length()).trim();
            plainBody = plainBody.startsWith(trigger)
                    ? plainBody.substring(trigger.length()).trim() : plainBody.trim();
            if (plainBody.isBlank()) {
                scheduleMessage(player, "global-empty-message");
                return null;
            }
        }

        int maximum = current.maximumMessageLength();
        if (plainBody.length() > maximum) {
            scheduleMessage(player, "message-too-long",
                    Map.of("{maximum}", String.valueOf(maximum)));
            return null;
        }
        return new ChatMessage(global, global ? plainBody : body);
    }

    private void scheduleMessage(Player player, String key) {
        Bukkit.getScheduler().runTask(plugin, () -> send(player, key));
    }

    private void scheduleMessage(Player player, String key, Map<String, String> placeholders) {
        Bukkit.getScheduler().runTask(plugin, () -> send(player, key, placeholders));
    }

    private boolean canReceiveGlobal(Player player) {
        return ChatVisibilityPolicy.canReceiveGlobal(
                activeAreas.containsKey(player.getUniqueId()),
                globalVisibility.getOrDefault(player.getUniqueId(), true));
    }

    private Set<String> interceptedCommands() {
        return Set.of(value("intercepted-message-commands", "").split(",")).stream()
                .map(String::trim)
                .map(String::toLowerCase)
                .filter(value -> !value.isBlank())
                .collect(java.util.stream.Collectors.toSet());
    }

    private record ChatSettings(
            String globalTrigger,
            int maximumMessageLength,
            boolean historyEnabled,
            boolean notificationsEnabled,
            Set<String> interceptedCommands) {
        private static ChatSettings defaults() {
            return new ChatSettings("!%", 256, true, true, Set.of());
        }
    }

    private String[] tokenizeCommand(String rawCommand) {
        String command = rawCommand.startsWith("/") ? rawCommand.substring(1) : rawCommand;
        return command.trim().split("\\s+");
    }

    private String commandLabel(String rawLabel) {
        int namespaceSeparator = rawLabel.indexOf(':');
        return (namespaceSeparator >= 0
                ? rawLabel.substring(namespaceSeparator + 1) : rawLabel).toLowerCase();
    }

    private Player findOnlinePlayer(String name) {
        return Bukkit.getOnlinePlayers().stream()
                .filter(player -> player.getName().equalsIgnoreCase(name))
                .findFirst()
                .orElse(null);
    }

    private String value(String path, String fallback) {
        return config.getString("customchat." + path, fallback);
    }

    private boolean booleanValue(String path, boolean fallback) {
        return config.getBoolean("customchat." + path, fallback);
    }

    private int intValue(String path, int fallback) {
        return config.getInt("customchat." + path, fallback);
    }

    private void validateConfiguration() {
        String trigger = value("global-trigger", "");
        if (trigger.isBlank()) {
            plugin.getLogger().warning("CustomChat global-trigger is empty; global chat is disabled.");
        }
        if (intValue("maximum-message-length", 256) <= 0) {
            plugin.getLogger().warning("CustomChat maximum-message-length must be positive.");
        }
        if (intValue("history-size", 20) < 0) {
            plugin.getLogger().warning("CustomChat history-size cannot be negative.");
        }
    }

    private void migrateLegacyConfig() {
        if (plugin.getConfig().getConfigurationSection("customchat") != null) {
            return;
        }
        File legacyFile = new File(plugin.getDataFolder(), "customchat.yml");
        if (!legacyFile.isFile()) {
            return;
        }

        FileConfiguration legacy = YamlConfiguration.loadConfiguration(legacyFile);
        for (String key : legacy.getKeys(true)) {
            if (!legacy.isConfigurationSection(key)) {
                plugin.getConfig().set("customchat." + key, legacy.get(key));
            }
        }
        plugin.saveConfig();
        plugin.getLogger().info("Migrated customchat.yml into config.yml.");
    }

    private record ChatMessage(boolean global, String body) {
    }

    private void notifyParticipants(
            String areaId, Player excluded, String key, Map<String, String> placeholders) {
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (!player.equals(excluded)
                    && areaId.equals(activeAreas.get(player.getUniqueId()))) {
                send(player, key, placeholders);
            }
        }
    }

    private boolean checkPermission(Player player, String permission) {
        if (player.hasPermission(permission)) {
            return true;
        }
        send(player, "no-permission");
        return false;
    }

    private String format(Player player, String body) {
        return "&f" + player.getName() + "&7: &f" + body;
    }

    private void send(CommandSender target, String key) {
        send(target, key, Map.of());
    }

    private void send(CommandSender target, String key, Map<String, String> placeholders) {
        messages.send(target, "customchat." + key, "", placeholders);
    }

    private net.kyori.adventure.text.Component legacy(String message) {
        return LegacyComponentSerializer.legacyAmpersand().deserialize(message);
    }

    private List<String> partial(String input, List<String> values) {
        return values.stream().filter(value -> value.startsWith(input.toLowerCase())).toList();
    }

}
