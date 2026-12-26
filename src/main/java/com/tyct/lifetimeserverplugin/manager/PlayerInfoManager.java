package com.tyct.lifetimeserverplugin.manager;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.Statistic;

import java.io.File;
import java.sql.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.logging.Level;

/**
 * Central manager: HikariCP pool over a local SQLite database
 * (driver: org.xerial:sqlite-jdbc:3.49.1.0), schema initialization,
 * in-memory session caches, and snapshot assembly for
 * online and offline players.
 */
public final class PlayerInfoManager {

    private final JavaPlugin plugin;
    private final HikariDataSource ds;
    private final ExecutorService async;

    // ---- Live caches (online players only) ----
    private final Map<UUID, Long> sessionStart = new ConcurrentHashMap<>();
    private final Map<UUID, Long> lastActive = new ConcurrentHashMap<>();
    private final Map<UUID, InputState> inputState = new ConcurrentHashMap<>();
    private final Map<UUID, String> lastChat = new ConcurrentHashMap<>();
    private final Map<UUID, String> lastCommand = new ConcurrentHashMap<>();
    private final Map<UUID, Integer> sessionCount = new ConcurrentHashMap<>();

    public PlayerInfoManager(JavaPlugin plugin) {
        this.plugin = plugin;
        this.async = Executors.newFixedThreadPool(2, r -> {
            Thread t = new Thread(r, "PlayerInfo-Async");
            t.setDaemon(true);
            return t;
        });

        File dbFile = resolveDbFile();
        plugin.getLogger().info("Using local SQLite database: " + dbFile.getAbsolutePath());

        HikariConfig cfg = new HikariConfig();
        cfg.setDriverClassName("org.sqlite.JDBC");
        // WAL + busy_timeout enable concurrent readers and clean retries on writes
        cfg.setJdbcUrl("jdbc:sqlite:" + dbFile.getAbsolutePath()
                + "?journal_mode=WAL&busy_timeout=10000");
        // SQLite has exactly one writer - 4 connections are enough for a read/write mix
        cfg.setMaximumPoolSize(plugin.getConfig().getInt("sql.pool-size", 4));
        cfg.setPoolName("PlayerInfoPool");
        this.ds = new HikariDataSource(cfg);

        initSchema();
    }

    private File resolveDbFile() {
        String configured = plugin.getConfig().getString("sql.file", "playerinfo.db");
        File f = new File(configured);
        if (!f.isAbsolute()) {
            f = new File(plugin.getDataFolder(), configured);
        }
        File parent = f.getParentFile();
        if (parent != null && !parent.exists() && !parent.mkdirs()) {
            plugin.getLogger().warning("Could not create data directory: " + parent);
        }
        return f;
    }

    public void shutdown() {
        async.shutdownNow();
        try { ds.close(); } catch (Exception ignored) {}
    }

    private void async(Runnable r) {
        async.execute(() -> {
            try { r.run(); }
            catch (Throwable t) { plugin.getLogger().log(Level.WARNING, "Async task failed", t); }
        });
    }

    // =====================================================================
    // SQL schema (SQLite dialect)
    // =====================================================================

    private void initSchema() {
        String[] ddl = {
                """
                CREATE TABLE IF NOT EXISTS player_info_core (
                  uuid TEXT NOT NULL PRIMARY KEY,
                  last_name TEXT NOT NULL,
                  first_played INTEGER NOT NULL,
                  last_seen INTEGER NOT NULL,
                  last_login_ip TEXT,
                  session_count INTEGER NOT NULL DEFAULT 0,
                  total_playtime_ticks INTEGER NOT NULL DEFAULT 0,
                  last_logout_x REAL, last_logout_y REAL, last_logout_z REAL,
                  last_logout_world TEXT
                )
                """,
                """
                CREATE TABLE IF NOT EXISTS player_info_session (
                  uuid TEXT NOT NULL PRIMARY KEY,
                  session_start INTEGER NOT NULL,
                  last_active INTEGER NOT NULL,
                  input_forward INTEGER, input_backward INTEGER,
                  input_left INTEGER, input_right INTEGER,
                  input_jump INTEGER, input_sneak INTEGER, input_sprint INTEGER
                )
                """,
                """
                CREATE TABLE IF NOT EXISTS player_info_last_action (
                  uuid TEXT NOT NULL PRIMARY KEY,
                  last_damage_source TEXT, last_damage_amount REAL, last_damage_time INTEGER,
                  last_broken_block TEXT, last_broken_time INTEGER,
                  last_placed_block TEXT, last_placed_time INTEGER,
                  last_used_item TEXT, last_used_time INTEGER,
                  last_chat_message TEXT, last_chat_time INTEGER,
                  last_command TEXT, last_command_time INTEGER
                )
                """
        };
        try (Connection c = ds.getConnection(); Statement st = c.createStatement()) {
            for (String sql : ddl) st.executeUpdate(sql);
        } catch (SQLException e) {
            plugin.getLogger().log(Level.SEVERE, "Schema initialization failed", e);
        }
    }

    // =====================================================================
    // Event recording (called by the event handler)
    // =====================================================================

    public void recordJoin(Player player) {
        UUID uuid = player.getUniqueId();
        long now = System.currentTimeMillis();
        sessionStart.put(uuid, now);
        lastActive.put(uuid, now);
        sessionCount.put(uuid, sessionCount.getOrDefault(uuid, 0) + 1);

        String ip = getIp(player);
        long firstPlayed = player.getFirstPlayed();

        async(() -> {
            try (Connection c = ds.getConnection()) {
                try (PreparedStatement ps = c.prepareStatement(
                        "INSERT INTO player_info_core " +
                                "(uuid, last_name, first_played, last_seen, last_login_ip, session_count) " +
                                "VALUES (?, ?, ?, ?, ?, 1) " +
                                "ON CONFLICT(uuid) DO UPDATE SET " +
                                "last_name=excluded.last_name, last_seen=excluded.last_seen, " +
                                "last_login_ip=excluded.last_login_ip, session_count=session_count+1")) {
                    ps.setString(1, uuid.toString());
                    ps.setString(2, player.getName());
                    ps.setLong(3, firstPlayed);
                    ps.setLong(4, now);
                    ps.setString(5, ip);
                    ps.executeUpdate();
                }
                try (PreparedStatement ps = c.prepareStatement(
                        "REPLACE INTO player_info_session (uuid, session_start, last_active) VALUES (?, ?, ?)")) {
                    ps.setString(1, uuid.toString());
                    ps.setLong(2, now);
                    ps.setLong(3, now);
                    ps.executeUpdate();
                }
            } catch (SQLException e) {
                plugin.getLogger().log(Level.WARNING, "recordJoin failed", e);
            }
        });
    }

    public void recordQuit(Player player) {
        UUID uuid = player.getUniqueId();
        long now = System.currentTimeMillis();
        long playtimeTicks = player.getStatistic(Statistic.PLAY_ONE_MINUTE);
        Location loc = player.getLocation();

        sessionStart.remove(uuid);
        lastActive.remove(uuid);
        inputState.remove(uuid);
        sessionCount.remove(uuid);

        async(() -> {
            try (Connection c = ds.getConnection()) {
                try (PreparedStatement ps = c.prepareStatement(
                        "UPDATE player_info_core SET last_seen=?, total_playtime_ticks=?, " +
                                "last_logout_x=?, last_logout_y=?, last_logout_z=?, last_logout_world=? WHERE uuid=?")) {
                    ps.setLong(1, now);
                    ps.setLong(2, playtimeTicks);
                    ps.setDouble(3, loc.getX());
                    ps.setDouble(4, loc.getY());
                    ps.setDouble(5, loc.getZ());
                    ps.setString(6, loc.getWorld() != null ? loc.getWorld().getName() : null);
                    ps.setString(7, uuid.toString());
                    ps.executeUpdate();
                }
                try (PreparedStatement ps = c.prepareStatement(
                        "DELETE FROM player_info_session WHERE uuid=?")) {
                    ps.setString(1, uuid.toString());
                    ps.executeUpdate();
                }
            } catch (SQLException e) {
                plugin.getLogger().log(Level.WARNING, "recordQuit failed", e);
            }
        });
    }

    public void recordInput(Player player, Input input) {
        UUID uuid = player.getUniqueId();
        inputState.put(uuid, new InputState(
                input.isForward(), input.isBackward(), input.isLeft(), input.isRight(),
                input.isJump(), input.isSneak(), input.isSprint()));
        lastActive.put(uuid, System.currentTimeMillis());
    }

    public void recordMove(Player player, Location from, Location to) {
        // A pure rotation change does not count as active movement
        if (from.getBlockX() == to.getBlockX()
                && from.getBlockY() == to.getBlockY()
                && from.getBlockZ() == to.getBlockZ()) {
            return;
        }
        lastActive.put(player.getUniqueId(), System.currentTimeMillis());
    }

    public void recordDamage(Player player, String source, double amount) {
        long now = System.currentTimeMillis();
        async(() -> upsertAction(player.getUniqueId(),
                "INSERT INTO player_info_last_action (uuid, last_damage_source, last_damage_amount, last_damage_time) " +
                        "VALUES (?, ?, ?, ?) ON CONFLICT(uuid) DO UPDATE SET " +
                        "last_damage_source=excluded.last_damage_source, " +
                        "last_damage_amount=excluded.last_damage_amount, " +
                        "last_damage_time=excluded.last_damage_time",
                source, amount, now));
    }

    public void recordBlockBreak(Player player, Material material) {
        long now = System.currentTimeMillis();
        async(() -> upsertAction(player.getUniqueId(),
                "INSERT INTO player_info_last_action (uuid, last_broken_block, last_broken_time) " +
                        "VALUES (?, ?, ?) ON CONFLICT(uuid) DO UPDATE SET " +
                        "last_broken_block=excluded.last_broken_block, " +
                        "last_broken_time=excluded.last_broken_time",
                material.name(), now));
    }

    public void recordBlockPlace(Player player, Material material) {
        long now = System.currentTimeMillis();
        async(() -> upsertAction(player.getUniqueId(),
                "INSERT INTO player_info_last_action (uuid, last_placed_block, last_placed_time) " +
                        "VALUES (?, ?, ?) ON CONFLICT(uuid) DO UPDATE SET " +
                        "last_placed_block=excluded.last_placed_block, " +
                        "last_placed_time=excluded.last_placed_time",
                material.name(), now));
    }

    public void recordInteract(Player player, String itemName) {
        long now = System.currentTimeMillis();
        async(() -> upsertAction(player.getUniqueId(),
                "INSERT INTO player_info_last_action (uuid, last_used_item, last_used_time) " +
                        "VALUES (?, ?, ?) ON CONFLICT(uuid) DO UPDATE SET " +
                        "last_used_item=excluded.last_used_item, " +
                        "last_used_time=excluded.last_used_time",
                itemName, now));
    }

    public void recordChat(Player player, String message) {
        lastChat.put(player.getUniqueId(), message);
        if (!plugin.getConfig().getBoolean("privacy.store-chat", false)) return;
        long now = System.currentTimeMillis();
        async(() -> upsertAction(player.getUniqueId(),
                "INSERT INTO player_info_last_action (uuid, last_chat_message, last_chat_time) " +
                        "VALUES (?, ?, ?) ON CONFLICT(uuid) DO UPDATE SET " +
                        "last_chat_message=excluded.last_chat_message, " +
                        "last_chat_time=excluded.last_chat_time",
                message, now));
    }

    public void recordCommand(Player player, String command) {
        lastCommand.put(player.getUniqueId(), command);
        if (!plugin.getConfig().getBoolean("privacy.store-commands", false)) return;
        long now = System.currentTimeMillis();
        async(() -> upsertAction(player.getUniqueId(),
                "INSERT INTO player_info_last_action (uuid, last_command, last_command_time) " +
                        "VALUES (?, ?, ?) ON CONFLICT(uuid) DO UPDATE SET " +
                        "last_command=excluded.last_command, " +
                        "last_command_time=excluded.last_command_time",
                command, now));
    }

    private void upsertAction(UUID uuid, String sql, Object... params) {
        try (Connection c = ds.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, uuid.toString());
            for (int i = 0; i < params.length; i++) ps.setObject(i + 2, params[i]);
            ps.executeUpdate();
        } catch (SQLException e) {
            plugin.getLogger().log(Level.WARNING, "Last-action upsert failed", e);
        }
    }

    // =====================================================================
    // Command access (watch)
    // =====================================================================

    public InputState getInputState(UUID uuid) { return inputState.get(uuid); }
    public long getSessionStart(UUID uuid) { return sessionStart.getOrDefault(uuid, 0L); }
    public long getLastActive(UUID uuid) { return lastActive.getOrDefault(uuid, 0L); }
    public int getSessionCount(UUID uuid) { return sessionCount.getOrDefault(uuid, 0); }

    // =====================================================================
    // Snapshot - online
    // =====================================================================

    public Snapshot buildSnapshot(Player p, boolean includeNetwork, boolean includeChat) {
        Snapshot s = new Snapshot(p.getUniqueId(), p.getName(), true);
        long now = System.currentTimeMillis();

        // 1 - identity & connection
        List<String> identity = new ArrayList<>();
        identity.add("Name: " + p.getName());
        identity.add("DisplayName: " + plain(p.displayName()));
        identity.add("UUID: " + p.getUniqueId());
        identity.add("Online: yes");
        if (includeNetwork) {
            var addr = p.getAddress();
            identity.add("IP/Port: " + (addr != null
                    ? addr.getAddress().getHostAddress() + ":" + addr.getPort() : "n/a"));
            identity.add("Ping: " + p.getPing() + " ms");
            identity.add("Client-Brand: " + (p.getClientBrandName() != null ? p.getClientBrandName() : "unknown"));
        } else {
            identity.add("IP/Port: [permission missing]");
            identity.add("Ping: " + p.getPing() + " ms");
        }
        identity.add("Locale: " + p.locale().toString());
        identity.add("Protokollversion: " + p.getProtocolVersion());
        s.addSection("1 - Identity & Connection", identity);

        // 2 - position & environment
        List<String> pos = new ArrayList<>();
        Location loc = p.getLocation();
        World w = p.getWorld();
        pos.add("World: " + w.getName() + " (" + w.getEnvironment() + ")");
        pos.add(String.format("Koordinaten: X=%.2f Y=%.2f Z=%.2f  Yaw=%.1f Pitch=%.1f",
                loc.getX(), loc.getY(), loc.getZ(), loc.getYaw(), loc.getPitch()));
        pos.add("Biome: " + w.getBiome(loc).name());
        Location bed = p.getBedSpawnLocation();
        pos.add("Respawn: " + (bed != null
                ? String.format("%.1f/%.1f/%.1f (%s)", bed.getX(), bed.getY(), bed.getZ(),
                bed.getWorld() != null ? bed.getWorld().getName() : "?")
                : "not set"));
        Block below = w.getBlockAt(loc.clone().subtract(0, 1, 0));
        pos.add("Block below: " + below.getType().name());
        pos.add("Weather: " + (w.hasStorm() ? (w.isThundering() ? "Thunderstorm" : "Rain") : "Clear"));
        s.addSection("2 - Position & Environment", pos);

        // 3 - status & vitals
        List<String> status = new ArrayList<>();
        AttributeInstance maxHpAttr = p.getAttribute(Attribute.MAX_HEALTH);
        double maxHp = maxHpAttr != null ? maxHpAttr.getValue() : 20.0;
        status.add(String.format("Gesundheit: %.1f / %.1f", p.getHealth(), maxHp));
        status.add(String.format("Food: %d  Saturation: %.2f  Exhaustion: %.2f",
                p.getFoodLevel(), p.getSaturation(), p.getExhaustion()));
        status.add(String.format("XP: Level %d  Progress %.3f", p.getLevel(), p.getExp()));
        status.add("Game mode: " + p.getGameMode());
        status.add("Air: " + p.getRemainingAir() + " / " + p.getMaximumAir());
        status.add("Fire ticks: " + p.getFireTicks());
        status.add(String.format("Fall distance: %.2f", p.getFallDistance()));
        status.add("Movement: flying=" + p.isFlying() + " swimming=" + p.isSwimming()
                + " sneaking=" + p.isSneaking() + " sprinting=" + p.isSprinting()
                + " riding=" + p.isInsideVehicle());
        Collection<PotionEffect> effects = p.getActivePotionEffects();
        if (effects.isEmpty()) {
            status.add("Effects: none");
        } else {
            StringBuilder sb = new StringBuilder("Effects: ");
            for (PotionEffect e : effects) {
                sb.append(e.getType().getKey().getKey()).append(" ").append(e.getAmplifier() + 1)
                        .append(" (").append(e.getDuration() / 20).append("s), ");
            }
            sb.setLength(sb.length() - 2);
            status.add(sb.toString());
        }
        s.addSection("3 - Status & Vitals", status);

        // 4 - inventory & equipment
        List<String> inv = new ArrayList<>();
        inv.add("Main hand: " + formatItem(p.getInventory().getItemInMainHand()));
        inv.add("Off hand: " + formatItem(p.getInventory().getItemInOffHand()));
        ItemStack[] armor = p.getInventory().getArmorContents(); // boots, leggings, chestplate, helmet
        inv.add("Boots: " + formatItem(armor.length > 0 ? armor[0] : null));
        inv.add("Leggings: " + formatItem(armor.length > 1 ? armor[1] : null));
        inv.add("Chestplate: " + formatItem(armor.length > 2 ? armor[2] : null));
        inv.add("Helmet: " + formatItem(armor.length > 3 ? armor[3] : null));
        int enderCount = 0;
        for (ItemStack i : p.getEnderChest().getContents()) if (i != null && !i.getType().isAir()) enderCount++;
        inv.add("Ender chest: " + enderCount + " occupied slots");
        inv.add("Open inventory: " + p.getOpenInventory().getType().name());
        s.addSection("4 - Inventory & Equipment", inv);

        // 5 - history & statistics
        int blocksPlaced = 0;
        for (Material m : Registry.MATERIAL) {
            if (m.isItem() && m.isBlock() && !m.isAir()) {
                blocksPlaced += p.getStatistic(Statistic.USE_ITEM, m);
            }
        }

        List<String> hist = new ArrayList<>();
        hist.add("First join: " + new java.sql.Date(p.getFirstPlayed()));
        hist.add("Last login: " + new java.sql.Date(p.getLastSeen()));
        long ticks = p.getStatistic(Statistic.PLAY_ONE_MINUTE);
        hist.add("Play time: " + formatDuration(ticks * 50L));
        hist.add("Deaths: " + p.getStatistic(Statistic.DEATHS)
                + "  Player kills: " + p.getStatistic(Statistic.PLAYER_KILLS)
                + "  Mob kills: " + p.getStatistic(Statistic.MOB_KILLS));
        hist.add("Blocks mined: " + sumBlockStat(p, Statistic.MINE_BLOCK)
                + "  placed: " + blocksPlaced);
        hist.add(String.format("Distance: %.2f blocks", sumDistanceCm(p) / 100.0));
        s.addSection("5 - History & Statistics", hist);

        // 6 - permissions & moderation
        List<String> perms = new ArrayList<>();
        perms.add("OP: " + p.isOp());
        perms.add("Whitelist: " + p.isWhitelisted());
        BanEntry ban = Bukkit.getBanList(BanList.Type.NAME).getBanEntry(p.getName());
        perms.add("Ban: " + (ban != null ? "yes – " + ban.getReason() : "no"));
        perms.add("Vanish/visibility: " + (p.isInvisible() ? "hidden (isInvisible)" : "visible"));
        s.addSection("6 - Permissions & Moderation", perms);

        // 7 - movement: WASD input vs. external knockback
        List<String> move = new ArrayList<>();
        InputState in = inputState.get(p.getUniqueId());
        if (in != null) {
            move.add("WASD: forward=" + in.forward() + " backward=" + in.backward()
                    + " left=" + in.left() + " right=" + in.right()
                    + " jump=" + in.jump() + " sneak=" + in.sneak() + " sprint=" + in.sprint());
        } else {
            move.add("WASD: no InputEvent received yet");
        }
        var vel = p.getVelocity();
        double horiz = Math.hypot(vel.getX(), vel.getZ()) * 20.0;
        double vert = vel.getY() * 20.0;
        move.add(String.format("Velocity: horizontal=%.2f b/s  vertical=%.2f b/s", horiz, vert));
        long lastAct = lastActive.getOrDefault(p.getUniqueId(), 0L);
        move.add("Last active movement: " + (lastAct == 0 ? "n/a" : formatDuration(now - lastAct) + " ago"));
        move.add("Water/Lava: inWater=" + p.isInWater() + " inLava=" + p.isInLava()
                + " vehicle=" + p.isInsideVehicle());
        boolean externalPush = (in == null || (!in.forward() && !in.backward() && !in.left() && !in.right()))
                && horiz > 0.5;
        move.add("External knockback detected: " + externalPush);
        s.addSection("7 - Movement: WASD input vs. external knockback", move);

        // 8 - current session
        List<String> sess = new ArrayList<>();
        long start = sessionStart.getOrDefault(p.getUniqueId(), now);
        sess.add("Session start: " + new java.sql.Date(start));
        sess.add("Session duration: " + formatDuration(now - start));
        sess.add("AFK/idle: " + formatDuration(now - lastActive.getOrDefault(p.getUniqueId(), now)));
        sess.add("Session count (runtime): " + getSessionCount(p.getUniqueId()));
        s.addSection("8 - Current session", sess);

        // 9 - network & anti-cheat
        List<String> net = new ArrayList<>();
        net.add("Packets/s: n/a (requires ProtocolLib)");
        net.add("CPS: n/a (requires ProtocolLib)");
        net.add("Plugin channels: " + String.join(", ", p.getListeningPluginChannels()));
        net.add("View distance: " + p.getViewDistance()
                + "  Simulation distance: " + p.getSimulationDistance());
        net.add("Current chunk loaded: " + p.getWorld().getChunkAt(loc).isLoaded());
        s.addSection("9 - Network & anti-cheat", net);

        // 10 - interaction & world actions
        List<String> inter = new ArrayList<>();
        LastAction la = loadLastAction(p.getUniqueId());
        if (la != null) {
            if (la.lastDamageSource() != null)
                inter.add("Last damage: " + la.lastDamageSource() + " (" + la.lastDamageAmount()
                        + ") at " + new java.sql.Date(la.lastDamageTime()));
            if (la.lastBrokenBlock() != null)
                inter.add("Last block broken: " + la.lastBrokenBlock() + " at " + new java.sql.Date(la.lastBrokenTime()));
            if (la.lastPlacedBlock() != null)
                inter.add("Last block placed: " + la.lastPlacedBlock() + " at " + new java.sql.Date(la.lastPlacedTime()));
            if (la.lastUsedItem() != null)
                inter.add("Last item used: " + la.lastUsedItem() + " at " + new java.sql.Date(la.lastUsedTime()));
        } else {
            inter.add("No last-action data");
        }
        if (includeChat) {
            inter.add("Last chat message: " + lastChat.getOrDefault(p.getUniqueId(), "n/a"));
            inter.add("Last command: " + lastCommand.getOrDefault(p.getUniqueId(), "n/a"));
        } else {
            inter.add("Chat/command: [permission missing]");
        }
        Block targetBlock = p.getTargetBlockExact(100);
        if (targetBlock != null) {
            inter.add(String.format("Target block: %s @ %.1f m", targetBlock.getType().name(),
                    loc.distance(targetBlock.getLocation())));
        } else {
            inter.add("Target block: none");
        }
        Entity targetEntity = p.getTargetEntity(100);
        if (targetEntity != null) {
            inter.add(String.format("Target entity: %s @ %.1f m", targetEntity.getType().name(),
                    loc.distance(targetEntity.getLocation())));
        } else {
            inter.add("Target entity: none");
        }
        s.addSection("10 - Interaction & world actions", inter);

        return s;
    }

    // =====================================================================
    // Snapshot - offline
    // =====================================================================

    public Snapshot buildOfflineSnapshot(UUID uuid) {
        CoreRow core = loadCore(uuid);
        if (core == null) {
            Snapshot s = new Snapshot(uuid, "unknown", false);
            s.addSection("Offline", List.of("No saved data for this UUID."));
            return s;
        }
        Snapshot s = new Snapshot(uuid, core.lastName(), false);

        List<String> identity = new ArrayList<>();
        identity.add("Name: " + core.lastName());
        identity.add("UUID: " + uuid);
        identity.add("Online: no");
        identity.add("Last IP: " + (core.lastLoginIp() != null ? core.lastLoginIp() : "n/a"));
        s.addSection("1 - Identity & Connection (Offline)", identity);

        List<String> hist = new ArrayList<>();
        hist.add("First join: " + new java.sql.Date(core.firstPlayed()));
        hist.add("Last login/logout: " + new java.sql.Date(core.lastSeen()));
        hist.add("Play time: " + formatDuration(core.totalPlaytimeTicks() * 50L));
        hist.add("Session count: " + core.sessionCount());
        if (core.logoutWorld() != null) {
            hist.add(String.format("Last position: %.2f/%.2f/%.2f (%s)",
                    core.logoutX(), core.logoutY(), core.logoutZ(), core.logoutWorld()));
        }
        s.addSection("5 - History & Statistics (Offline)", hist);

        LastAction la = loadLastAction(uuid);
        List<String> inter = new ArrayList<>();
        if (la != null) {
            if (la.lastDamageSource() != null)
                inter.add("Last damage: " + la.lastDamageSource() + " (" + la.lastDamageAmount() + ")");
            if (la.lastBrokenBlock() != null)
                inter.add("Last block broken: " + la.lastBrokenBlock());
            if (la.lastPlacedBlock() != null)
                inter.add("Last block placed: " + la.lastPlacedBlock());
            if (la.lastChatMessage() != null)
                inter.add("Last chat message: " + la.lastChatMessage());
            if (la.lastCommand() != null)
                inter.add("Last command: " + la.lastCommand());
        } else {
            inter.add("No last-action data");
        }
        s.addSection("10 - Interaction (Offline)", inter);

        s.addSection("Note", List.of(
                "Live values (position, ping, WASD, inventory, status) are not available for offline players."));
        return s;
    }

    // =====================================================================
    // SQL loader
    // =====================================================================

    private CoreRow loadCore(UUID uuid) {
        try (Connection c = ds.getConnection();
             PreparedStatement ps = c.prepareStatement(
                     "SELECT last_name, first_played, last_seen, last_login_ip, session_count, " +
                             "total_playtime_ticks, last_logout_x, last_logout_y, last_logout_z, last_logout_world " +
                             "FROM player_info_core WHERE uuid=?")) {
            ps.setString(1, uuid.toString());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return new CoreRow(
                            rs.getString("last_name"),
                            rs.getLong("first_played"),
                            rs.getLong("last_seen"),
                            rs.getString("last_login_ip"),
                            rs.getInt("session_count"),
                            rs.getLong("total_playtime_ticks"),
                            rs.getObject("last_logout_x") != null ? rs.getDouble("last_logout_x") : null,
                            rs.getObject("last_logout_y") != null ? rs.getDouble("last_logout_y") : null,
                            rs.getObject("last_logout_z") != null ? rs.getDouble("last_logout_z") : null,
                            rs.getString("last_logout_world"));
                }
            }
        } catch (SQLException e) {
            plugin.getLogger().log(Level.WARNING, "loadCore failed", e);
        }
        return null;
    }

    private LastAction loadLastAction(UUID uuid) {
        try (Connection c = ds.getConnection();
             PreparedStatement ps = c.prepareStatement(
                     "SELECT * FROM player_info_last_action WHERE uuid=?")) {
            ps.setString(1, uuid.toString());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return new LastAction(
                            rs.getString("last_damage_source"),
                            rs.getObject("last_damage_amount") != null ? rs.getDouble("last_damage_amount") : null,
                            rs.getObject("last_damage_time") != null ? rs.getLong("last_damage_time") : null,
                            rs.getString("last_broken_block"),
                            rs.getObject("last_broken_time") != null ? rs.getLong("last_broken_time") : null,
                            rs.getString("last_placed_block"),
                            rs.getObject("last_placed_time") != null ? rs.getLong("last_placed_time") : null,
                            rs.getString("last_used_item"),
                            rs.getObject("last_used_time") != null ? rs.getLong("last_used_time") : null,
                            rs.getString("last_chat_message"),
                            rs.getObject("last_chat_time") != null ? rs.getLong("last_chat_time") : null,
                            rs.getString("last_command"),
                            rs.getObject("last_command_time") != null ? rs.getLong("last_command_time") : null);
                }
            }
        } catch (SQLException e) {
            plugin.getLogger().log(Level.WARNING, "loadLastAction failed", e);
        }
        return null;
    }

    // =====================================================================
    // Formatting helpers
    // =====================================================================

    private static String plain(net.kyori.adventure.text.Component c) {
        return c == null ? "" : PlainTextComponentSerializer.plainText().serialize(c);
    }

    private static String getIp(Player p) {
        return p.getAddress() != null ? p.getAddress().getAddress().getHostAddress() : null;
    }

    private static String formatDuration(long millis) {
        if (millis <= 0) return "0s";
        long s = millis / 1000;
        long h = s / 3600; s %= 3600;
        long m = s / 60; s %= 60;
        return String.format("%dh %dm %ds", h, m, s);
    }

    private static String formatItem(ItemStack item) {
        if (item == null || item.getType().isAir()) return "Air";
        StringBuilder sb = new StringBuilder();
        sb.append(item.getAmount()).append("x ").append(item.getType().name());
        if (item.hasItemMeta() && item.getItemMeta().hasDisplayName()) {
            sb.append(" (\"").append(plain(item.getItemMeta().displayName())).append("\")");
        }
        if (!item.getEnchantments().isEmpty()) {
            sb.append(" [");
            item.getEnchantments().forEach((ench, lvl) ->
                    sb.append(ench.getKey().getKey()).append(" ").append(lvl).append(", "));
            sb.setLength(sb.length() - 2);
            sb.append("]");
        }
        return sb.toString();
    }

    private static long sumBlockStat(Player p, Statistic stat) {
        long sum = 0;
        for (Material m : Material.values()) {
            if (!m.isBlock()) continue;
            sum += p.getStatistic(stat, m);
        }
        return sum;
    }

    private static long sumDistanceCm(Player p) {
        long cm = 0;
        for (Statistic s : new Statistic[]{
                Statistic.WALK_ONE_CM, Statistic.SPRINT_ONE_CM, Statistic.CROUCH_ONE_CM,
                Statistic.SWIM_ONE_CM, Statistic.FLY_ONE_CM, Statistic.AVIATE_ONE_CM,
                Statistic.BOAT_ONE_CM, Statistic.MINECART_ONE_CM,
                Statistic.HORSE_ONE_CM, Statistic.PIG_ONE_CM}) {
            cm += p.getStatistic(s);
        }
        return cm;
    }

    // =====================================================================
    // Records and snapshot container
    // =====================================================================

    public record InputState(boolean forward, boolean backward, boolean left, boolean right,
                             boolean jump, boolean sneak, boolean sprint) {}

    private record CoreRow(String lastName, long firstPlayed, long lastSeen, String lastLoginIp,
                           int sessionCount, long totalPlaytimeTicks,
                           Double logoutX, Double logoutY, Double logoutZ, String logoutWorld) {}

    private record LastAction(String lastDamageSource, Double lastDamageAmount, Long lastDamageTime,
                              String lastBrokenBlock, Long lastBrokenTime,
                              String lastPlacedBlock, Long lastPlacedTime,
                              String lastUsedItem, Long lastUsedTime,
                              String lastChatMessage, Long lastChatTime,
                              String lastCommand, Long lastCommandTime) {}

    /** Ordered container for sections. */
    public static final class Snapshot {
        private final UUID uuid;
        private final String name;
        private final boolean online;
        private final Map<String, List<String>> sections = new LinkedHashMap<>();

        public Snapshot(UUID uuid, String name, boolean online) {
            this.uuid = uuid;
            this.name = name;
            this.online = online;
        }

        public void addSection(String title, List<String> lines) { sections.put(title, lines); }
        public Map<String, List<String>> sections() { return sections; }
        public UUID uuid() { return uuid; }
        public String name() { return name; }
        public boolean online() { return online; }
    }
}