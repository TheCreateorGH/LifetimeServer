package com.tyct.lifetimeserverplugin.manager;

import com.tyct.lifetimeserverplugin.utils.MessageSender;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

public final class GroupManager {
    private static final String GROUPS_PATH = "groups";
    private static final String INVITES_PATH = "group-invites";

    private final JavaPlugin plugin;
    private final MessageSender messages;
    private final NicknameManager nicknames;
    private final NameColorManager colors;
    private final Map<String, GroupState> groups = new LinkedHashMap<>();
    private final Map<UUID, String> groupOf = new LinkedHashMap<>();
    private final Map<UUID, String> invites = new LinkedHashMap<>();

    public GroupManager(JavaPlugin plugin, NicknameManager nicknames, NameColorManager colors) {
        this.plugin = plugin;
        this.messages = new MessageSender();
        this.nicknames = nicknames;
        this.colors = colors;
        reloadConfiguration();
    }

    public static boolean isValidGroupName(String name) {
        return GroupNameRules.isValid(name);
    }

    public String groupOf(UUID uuid) {
        return groupOf.get(uuid);
    }

    public GroupState group(String name) {
        if (name == null) {
            return null;
        }
        GroupState exact = groups.get(name);
        if (exact != null) {
            return exact;
        }
        String lower = name.toLowerCase(Locale.ROOT);
        for (GroupState group : groups.values()) {
            if (group.name().toLowerCase(Locale.ROOT).equals(lower)) {
                return group;
            }
        }
        return null;
    }

    public Collection<GroupState> groups() {
        return List.copyOf(groups.values());
    }

    public boolean isMember(UUID uuid) {
        return groupOf.containsKey(uuid);
    }

    public void updateTab(Player player) {
        String name = groupOf.get(player.getUniqueId());
        GroupState group = name == null ? null : groups.get(name);
        String tab = TabNames.format(
                group == null ? null : group.name(),
                colors.getColorCode(player.getUniqueId()),
                nicknames.getDisplayName(player));
        player.playerListName(LegacyComponentSerializer.legacyAmpersand().deserialize(tab));
    }

    public void onJoin(Player player) {
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            if (player.isOnline()) {
                updateTab(player);
            }
        }, 2L);
    }

    public void create(CommandSender sender, String name) {
        Player player = playerOf(sender);
        if (player == null) {
            messages.send(sender, "groups.player-only",
                    "&cOnly players can use this command.", Map.of());
            return;
        }
        if (groupOf.containsKey(player.getUniqueId())) {
            messages.send(player, "groups.already-in-group",
                    "&cYou are already in a group.", Map.of());
            return;
        }
        if (group(name) != null) {
            messages.send(player, "groups.group-exists",
                    "&cThat group already exists.", Map.of());
            return;
        }
        GroupState group = new GroupState(name, player.getUniqueId(), player.getName());
        group.addMember(player.getUniqueId(), player.getName());
        groups.put(name, group);
        groupOf.put(player.getUniqueId(), name);
        save();
        updateTab(player);
        messages.broadcast("groups.created",
                "&d{player} &7created group &d{group}&7.",
                Map.of("player", player.getName(), "group", name));
    }

    public void invite(CommandSender sender, String targetName) {
        Player player = playerOf(sender);
        if (player == null) {
            messages.send(sender, "groups.player-only",
                    "&cOnly players can use this command.", Map.of());
            return;
        }
        String groupName = groupOf.get(player.getUniqueId());
        if (groupName == null) {
            messages.send(player, "groups.not-in-group",
                    "&cYou are not in a group.", Map.of());
            return;
        }
        GroupState group = groups.get(groupName);
        if (group == null) {
            groupOf.remove(player.getUniqueId());
            save();
            return;
        }
        if (!group.owner().equals(player.getUniqueId())) {
            messages.send(player, "groups.only-owner-invite",
                    "&cOnly the group owner can send invitations.", Map.of());
            return;
        }
        Player target = resolveOnline(targetName);
        if (target == null) {
            messages.send(player, "groups.target-not-found",
                    "&cPlayer not found or not online.", Map.of());
            return;
        }
        if (groupOf.containsKey(target.getUniqueId())) {
            messages.send(player, "groups.target-already-in-group",
                    "&cThat player is already in a group.", Map.of());
            return;
        }
        invites.put(target.getUniqueId(), group.name());
        save();
        messages.send(target, "groups.invited",
                "&7You were invited to group &d{group}&7. Use &e/group accept&7.",
                Map.of("group", group.name()));
        messages.send(player, "groups.invitation-sent",
                "&aInvitation sent to &e{player}&a.",
                Map.of("player", target.getName()));
    }

    public void accept(CommandSender sender) {
        Player player = playerOf(sender);
        if (player == null) {
            messages.send(sender, "groups.player-only",
                    "&cOnly players can use this command.", Map.of());
            return;
        }
        String invited = invites.get(player.getUniqueId());
        if (invited == null) {
            messages.send(player, "groups.no-invite",
                    "&cYou have no pending group invitation.", Map.of());
            return;
        }
        GroupState group = groups.get(invited);
        if (group == null) {
            invites.remove(player.getUniqueId());
            save();
            messages.send(player, "groups.group-gone",
                    "&cThat group no longer exists.", Map.of());
            return;
        }
        if (groupOf.containsKey(player.getUniqueId())) {
            messages.send(player, "groups.already-in-group",
                    "&cYou are already in a group.", Map.of());
            return;
        }
        group.addMember(player.getUniqueId(), player.getName());
        groupOf.put(player.getUniqueId(), group.name());
        invites.remove(player.getUniqueId());
        save();
        updateTab(player);
        messages.broadcast("groups.joined",
                "&d{player} &7joined group &d{group}&7.",
                Map.of("player", player.getName(), "group", group.name()));
    }

    public void leave(CommandSender sender) {
        Player player = playerOf(sender);
        if (player == null) {
            messages.send(sender, "groups.player-only",
                    "&cOnly players can use this command.", Map.of());
            return;
        }
        String groupName = groupOf.get(player.getUniqueId());
        if (groupName == null) {
            messages.send(player, "groups.not-in-group",
                    "&cYou are not in a group.", Map.of());
            return;
        }
        GroupState group = groups.get(groupName);
        if (group == null) {
            groupOf.remove(player.getUniqueId());
            save();
            return;
        }
        if (group.owner().equals(player.getUniqueId())) {
            messages.send(player, "groups.owner-leave",
                    "&cAs the owner, you must disband the group with &e/group disband&c.",
                    Map.of());
            return;
        }
        group.removeMember(player.getUniqueId());
        groupOf.remove(player.getUniqueId());
        save();
        updateTab(player);
        messages.send(player, "groups.left",
                "&7You left group &d{group}&7.",
                Map.of("group", group.name()));
    }

    public void info(CommandSender sender) {
        Player player = playerOf(sender);
        if (player == null) {
            messages.send(sender, "groups.player-only",
                    "&cOnly players can use this command.", Map.of());
            return;
        }
        String groupName = groupOf.get(player.getUniqueId());
        if (groupName == null) {
            messages.send(player, "groups.not-in-group-info",
                    "&7You are not currently in a group.", Map.of());
            return;
        }
        GroupState group = groups.get(groupName);
        if (group == null) {
            groupOf.remove(player.getUniqueId());
            save();
            return;
        }
        sendGroupInfo(sender, group);
    }

    public void kick(CommandSender sender, String targetName) {
        Player player = playerOf(sender);
        if (player == null) {
            messages.send(sender, "groups.player-only",
                    "&cOnly players can use this command.", Map.of());
            return;
        }
        String groupName = groupOf.get(player.getUniqueId());
        GroupState group = groupName == null ? null : groups.get(groupName);
        if (group == null || !group.owner().equals(player.getUniqueId())) {
            messages.send(player, "groups.only-owner-kick",
                    "&cOnly the group owner can remove members.", Map.of());
            return;
        }
        Player target = resolveOnline(targetName);
        if (target == null) {
            messages.send(player, "groups.target-not-found",
                    "&cPlayer not found or not online.", Map.of());
            return;
        }
        group.removeMember(target.getUniqueId());
        groupOf.remove(target.getUniqueId());
        save();
        updateTab(target);
        messages.send(player, "groups.removed-from-group",
                "&c{player} was removed from the group.",
                Map.of("player", target.getName()));
        messages.send(target, "groups.removed-you",
                "&cYou were removed from group &d{group}&c.",
                Map.of("group", group.name()));
    }

    public void disband(CommandSender sender) {
        Player player = playerOf(sender);
        if (player == null) {
            messages.send(sender, "groups.player-only",
                    "&cOnly players can use this command.", Map.of());
            return;
        }
        String groupName = groupOf.get(player.getUniqueId());
        GroupState group = groupName == null ? null : groups.get(groupName);
        if (group == null || !group.owner().equals(player.getUniqueId())) {
            messages.send(player, "groups.only-owner-disband",
                    "&cOnly the group owner can disband the group.", Map.of());
            return;
        }
        String name = group.name();
        disbandGroup(group);
        messages.broadcast("groups.disbanded",
                "&7Group &d{group} &7was disbanded.",
                Map.of("group", name));
    }

    public void adminList(CommandSender sender) {
        if (!requireAdmin(sender)) {
            return;
        }
        messages.send(sender, "groups.admin-list-header",
                "&7Existing groups:", Map.of());
        if (groups.isEmpty()) {
            messages.send(sender, "groups.admin-list-empty",
                    "&7No groups exist.", Map.of());
            return;
        }
        for (GroupState group : groups.values()) {
            messages.send(sender, "groups.admin-list-entry",
                    "&8- &d{group} &7({count} members, owner: {owner})",
                    Map.of("group", group.name(),
                            "count", String.valueOf(group.members.size()),
                            "owner", group.ownerName()));
        }
    }

    public void adminInfo(CommandSender sender, String name) {
        if (!requireAdmin(sender)) {
            return;
        }
        GroupState group = group(name);
        if (group == null) {
            messages.send(sender, "groups.admin-group-not-found",
                    "&cThat group does not exist.", Map.of());
            return;
        }
        sendGroupInfo(sender, group);
    }

    public void adminRemove(CommandSender sender, String targetName) {
        if (!requireAdmin(sender)) {
            return;
        }
        Player target = resolveOnline(targetName);
        if (target == null) {
            messages.send(sender, "groups.target-not-found",
                    "&cPlayer not found or not online.", Map.of());
            return;
        }
        String groupName = groupOf.get(target.getUniqueId());
        if (groupName == null) {
            messages.send(sender, "groups.admin-player-not-in-group",
                    "&cThat player is not in a group.", Map.of());
            return;
        }
        GroupState group = groups.get(groupName);
        if (group == null) {
            groupOf.remove(target.getUniqueId());
            save();
            return;
        }
        group.removeMember(target.getUniqueId());
        groupOf.remove(target.getUniqueId());
        save();
        updateTab(target);
        messages.send(sender, "groups.admin-removed",
                "&c{player} was removed from &d{group} &cby an administrator.",
                Map.of("player", target.getName(), "group", group.name()));
        messages.send(target, "groups.admin-removed-target",
                "&cYou were removed from group &d{group} &cby an administrator.",
                Map.of("group", group.name()));
    }

    public void adminDisband(CommandSender sender, String name) {
        if (!requireAdmin(sender)) {
            return;
        }
        GroupState group = group(name);
        if (group == null) {
            messages.send(sender, "groups.admin-group-not-found",
                    "&cThat group does not exist.", Map.of());
            return;
        }
        String groupName = group.name();
        disbandGroup(group);
        messages.broadcast("groups.admin-disbanded",
                "&cGroup &d{group} &cwas disbanded by an administrator.",
                Map.of("group", groupName));
    }

    public void adminAdd(CommandSender sender, String targetName, String groupName) {
        if (!requireAdmin(sender)) {
            return;
        }
        Player target = resolveOnline(targetName);
        if (target == null) {
            messages.send(sender, "groups.target-not-found",
                    "&cPlayer not found or not online.", Map.of());
            return;
        }
        GroupState group = group(groupName);
        if (group == null) {
            messages.send(sender, "groups.admin-group-not-found",
                    "&cThat group does not exist.", Map.of());
            return;
        }
        if (groupOf.containsKey(target.getUniqueId())) {
            messages.send(sender, "groups.admin-add-already",
                    "&cThat player is already in a group.", Map.of());
            return;
        }
        group.addMember(target.getUniqueId(), target.getName());
        groupOf.put(target.getUniqueId(), group.name());
        save();
        updateTab(target);
        messages.send(sender, "groups.admin-add",
                "&a{player} was added to group &d{group}&a.",
                Map.of("player", target.getName(), "group", group.name()));
        messages.send(target, "groups.admin-add-target",
                "&aYou were added to group &d{group}&a by an administrator.",
                Map.of("group", group.name()));
    }

    public void adminPromote(CommandSender sender, String targetName) {
        if (!requireAdmin(sender)) {
            return;
        }
        Player target = resolveOnline(targetName);
        if (target == null) {
            messages.send(sender, "groups.target-not-found",
                    "&cPlayer not found or not online.", Map.of());
            return;
        }
        String groupName = groupOf.get(target.getUniqueId());
        GroupState group = groupName == null ? null : groups.get(groupName);
        if (group == null) {
            messages.send(sender, "groups.admin-player-not-in-group",
                    "&cThat player is not in a group.", Map.of());
            return;
        }
        if (group.owner().equals(target.getUniqueId())) {
            messages.send(sender, "groups.admin-promote-owner",
                    "&cThat player is already the group owner.", Map.of());
            return;
        }
        UUID previousOwner = group.owner();
        String previousOwnerName = group.ownerName();
        group.owner(target.getUniqueId());
        group.ownerName(target.getName());
        save();
        updateTab(target);
        Player previous = Bukkit.getPlayer(previousOwner);
        if (previous != null && previous.isOnline()) {
            updateTab(previous);
        }
        messages.send(sender, "groups.admin-promoted",
                "&a{target} &7is now the owner of group &d{group}&a.",
                Map.of("target", target.getName(), "group", group.name()));
        messages.send(target, "groups.admin-promoted-target",
                "&aYou are now the owner of group &d{group}&a.",
                Map.of("group", group.name()));
        if (previous != null && previous.isOnline()) {
            messages.send(previous, "groups.admin-promoted-previous",
                    "&cYou are no longer the owner of group &d{group}&c.",
                    Map.of("group", group.name()));
        }
    }

    private void sendGroupInfo(CommandSender sender, GroupState group) {
        messages.send(sender, "groups.info-group",
                "&7Group: &d{group}", Map.of("group", group.name()));
        messages.send(sender, "groups.info-owner",
                "&8- &7Owner: &f{owner}", Map.of("owner", group.ownerName()));
        messages.send(sender, "groups.info-members",
                "&8- &7Members: &f{count}",
                Map.of("count", String.valueOf(group.members.size())));
        for (String member : group.members().values()) {
            messages.send(sender, "groups.info-member",
                    "&8  • &f{member}", Map.of("member", member));
        }
    }

    private void disbandGroup(GroupState group) {
        for (UUID member : new ArrayList<>(group.members().keySet())) {
            groupOf.remove(member);
            Player player = Bukkit.getPlayer(member);
            if (player != null && player.isOnline()) {
                updateTab(player);
            }
        }
        invites.entrySet().removeIf(entry -> entry.getValue().equals(group.name()));
        groups.remove(group.name());
        save();
    }

    private boolean requireAdmin(CommandSender sender) {
        if (sender instanceof Player player && player.hasPermission("lts.groups.admin")) {
            return true;
        }
        messages.send(sender, "groups.admin-no-permission",
                "&cYou do not have permission to do that.", Map.of());
        return false;
    }

    private Player playerOf(CommandSender sender) {
        return sender instanceof Player player ? player : null;
    }

    private Player resolveOnline(String name) {
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (player.getName().equalsIgnoreCase(name)) {
                return player;
            }
        }
        return null;
    }

    public void reloadConfiguration() {
        groups.clear();
        groupOf.clear();
        invites.clear();
        ConfigurationSection root = plugin.getConfig().getConfigurationSection(GROUPS_PATH);
        if (root != null) {
            for (String name : root.getKeys(false)) {
                ConfigurationSection section = root.getConfigurationSection(name);
                if (section == null) {
                    continue;
                }
                try {
                    UUID owner = UUID.fromString(section.getString("owner"));
                    String ownerName = section.getString("owner-name", "");
                    ConfigurationSection members = section.getConfigurationSection("members");
                    GroupState group = new GroupState(name, owner, ownerName);
                    if (members != null) {
                        for (String key : members.getKeys(false)) {
                            try {
                                group.addMember(UUID.fromString(key), members.getString(key, ""));
                            } catch (IllegalArgumentException exception) {
                                plugin.getLogger().warning("Ignoring invalid group member UUID: " + key);
                            }
                        }
                    }
                    groups.put(name, group);
                    groupOf.put(owner, name);
                    for (UUID member : group.members().keySet()) {
                        groupOf.put(member, name);
                    }
                } catch (IllegalArgumentException exception) {
                    plugin.getLogger().warning("Ignoring invalid group: " + name);
                }
            }
        }
        ConfigurationSection inviteRoot = plugin.getConfig().getConfigurationSection(INVITES_PATH);
        if (inviteRoot != null) {
            for (String key : inviteRoot.getKeys(false)) {
                try {
                    UUID uuid = UUID.fromString(key);
                    String groupName = inviteRoot.getString(key);
                    if (groupName != null && group(groupName) != null) {
                        invites.put(uuid, groupName);
                    }
                } catch (IllegalArgumentException exception) {
                    plugin.getLogger().warning("Ignoring invalid group invite UUID: " + key);
                }
            }
        }
    }

    public void refreshOnline() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            updateTab(player);
        }
    }

    private void save() {
        plugin.getConfig().set(GROUPS_PATH, null);
        ConfigurationSection root = plugin.getConfig().createSection(GROUPS_PATH);
        for (GroupState group : groups.values()) {
            ConfigurationSection section = root.createSection(group.name());
            section.set("owner", group.owner().toString());
            section.set("owner-name", group.ownerName());
            ConfigurationSection members = section.createSection("members");
            group.members().forEach((uuid, name) -> members.set(uuid.toString(), name));
        }
        plugin.getConfig().set(INVITES_PATH, null);
        ConfigurationSection inviteRoot = plugin.getConfig().createSection(INVITES_PATH);
        invites.forEach((uuid, groupName) -> inviteRoot.set(uuid.toString(), groupName));
        plugin.saveConfig();
    }

    public static final class GroupState {
        private final String name;
        private UUID owner;
        private String ownerName;
        private final Map<UUID, String> members = new LinkedHashMap<>();

        public GroupState(String name, UUID owner, String ownerName) {
            this.name = name;
            this.owner = owner;
            this.ownerName = ownerName;
        }

        public String name() {
            return name;
        }

        public UUID owner() {
            return owner;
        }

        public String ownerName() {
            return ownerName;
        }

        public void ownerName(String ownerName) {
            this.ownerName = ownerName;
        }

        public void owner(UUID owner) {
            this.owner = owner;
        }

        public Map<UUID, String> members() {
            return java.util.Collections.unmodifiableMap(members);
        }

        public boolean addMember(UUID uuid, String name) {
            return members.putIfAbsent(uuid, name) == null;
        }

        public boolean removeMember(UUID uuid) {
            return members.remove(uuid) != null;
        }

        public int size() {
            return members.size();
        }
    }
}