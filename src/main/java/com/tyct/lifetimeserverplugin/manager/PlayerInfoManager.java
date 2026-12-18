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

import java.sql.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.logging.Level;

/**
 * Zentraler Manager: HikariCP-Pool, SQL-Schema, In-Memory-Session-Caches
 * und Assemblierung der Snapshots für Online- und Offline-Spieler.
 */
public final class PlayerInfoManager {

    private final JavaPlugin plugin;
    private final HikariDataSource ds;
    private final ExecutorService async;

    // ---- Live-Caches (nur für Online-Spieler) ----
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

        HikariConfig cfg = new HikariConfig();
        cfg.setJdbcUrl(plugin.getConfig().getString("sql.jdbc-url",
                "jdbc:mysql://localhost:3306/playerinfo?useSSL=false&serverTimezone=UTC"));
        cfg.setUsername(plugin.getConfig().getString("sql.username", "root"));
        cfg.setPassword(plugin.getConfig().getString("sql.password", ""));
        cfg.setMaximumPoolSize(plugin.getConfig().getInt("sql.pool-size", 8));
        cfg.setPoolName("PlayerInfoPool");
        this.ds = new HikariDataSource(cfg);

        initSchema();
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
    // SQL-Schema
    // =====================================================================

    private void initSchema() {
        String[] ddl = {
                """
            CREATE TABLE IF NOT EXISTS player_info_core (
              uuid CHAR(36) NOT NULL PRIMARY KEY,
              last_name VARCHAR(16) NOT NULL,
              first_played BIGINT NOT NULL,
              last_seen BIGINT NOT NULL,
              last_login_ip VARCHAR(45),
              session_count INT NOT NULL DEFAULT 0,
              total_playtime_ticks BIGINT NOT NULL DEFAULT 0,
              last_logout_x DOUBLE, last_logout_y DOUBLE, last_logout_z DOUBLE,
              last_logout_world VARCHAR(128)
            ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
            """,
                """
            CREATE TABLE IF NOT EXISTS player_info_session (
              uuid CHAR(36) NOT NULL PRIMARY KEY,
              session_start BIGINT NOT NULL,
              last_active BIGINT NOT NULL,
              input_forward BOOLEAN, input_backward BOOLEAN,
              input_left BOOLEAN, input_right BOOLEAN,
              input_jump BOOLEAN, input_sneak BOOLEAN, input_sprint BOOLEAN
            ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
            """,
                """
            CREATE TABLE IF NOT EXISTS player_info_last_action (
              uuid CHAR(36) NOT NULL PRIMARY KEY,
              last_damage_source VARCHAR(128), last_damage_amount DOUBLE, last_damage_time BIGINT,
              last_broken_block VARCHAR(64), last_broken_time BIGINT,
              last_placed_block VARCHAR(64), last_placed_time BIGINT,
              last_used_item VARCHAR(128), last_used_time BIGINT,
              last_chat_message VARCHAR(512), last_chat_time BIGINT,
              last_command VARCHAR(512), last_command_time BIGINT
            ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
            """
        };
        try (Connection c = ds.getConnection(); Statement st = c.createStatement()) {
            for (String sql : ddl) st.executeUpdate(sql);
        } catch (SQLException e) {
            plugin.getLogger().log(Level.SEVERE, "Schema-Initialisierung fehlgeschlagen", e);
        }
    }

    // =====================================================================
    // Event-Recording (vom EventHandler aufgerufen)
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
                                "ON DUPLICATE KEY UPDATE last_name=VALUES(last_name), last_seen=VALUES(last_seen), " +
                                "last_login_ip=VALUES(last_login_ip), session_count=session_count+1")) {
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
                plugin.getLogger().log(Level.WARNING, "recordJoin fehlgeschlagen", e);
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
                plugin.getLogger().log(Level.WARNING, "recordQuit fehlgeschlagen", e);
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
        // Reine Rotationsänderung zählt nicht als aktive Bewegung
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
                        "VALUES (?, ?, ?, ?) ON DUPLICATE KEY UPDATE " +
                        "last_damage_source=VALUES(last_damage_source), " +
                        "last_damage_amount=VALUES(last_damage_amount), last_damage_time=VALUES(last_damage_time)",
                source, amount, now));
    }

    public void recordBlockBreak(Player player, Material material) {
        long now = System.currentTimeMillis();
        async(() -> upsertAction(player.getUniqueId(),
                "INSERT INTO player_info_last_action (uuid, last_broken_block, last_broken_time) " +
                        "VALUES (?, ?, ?) ON DUPLICATE KEY UPDATE " +
                        "last_broken_block=VALUES(last_broken_block), last_broken_time=VALUES(last_broken_time)",
                material.name(), now));
    }

    public void recordBlockPlace(Player player, Material material) {
        long now = System.currentTimeMillis();
        async(() -> upsertAction(player.getUniqueId(),
                "INSERT INTO player_info_last_action (uuid, last_placed_block, last_placed_time) " +
                        "VALUES (?, ?, ?) ON DUPLICATE KEY UPDATE " +
                        "last_placed_block=VALUES(last_placed_block), last_placed_time=VALUES(last_placed_time)",
                material.name(), now));
    }

    public void recordInteract(Player player, String itemName) {
        long now = System.currentTimeMillis();
        async(() -> upsertAction(player.getUniqueId(),
                "INSERT INTO player_info_last_action (uuid, last_used_item, last_used_time) " +
                        "VALUES (?, ?, ?) ON DUPLICATE KEY UPDATE " +
                        "last_used_item=VALUES(last_used_item), last_used_time=VALUES(last_used_time)",
                itemName, now));
    }

    public void recordChat(Player player, String message) {
        lastChat.put(player.getUniqueId(), message);
        if (!plugin.getConfig().getBoolean("privacy.store-chat", false)) return;
        long now = System.currentTimeMillis();
        async(() -> upsertAction(player.getUniqueId(),
                "INSERT INTO player_info_last_action (uuid, last_chat_message, last_chat_time) " +
                        "VALUES (?, ?, ?) ON DUPLICATE KEY UPDATE " +
                        "last_chat_message=VALUES(last_chat_message), last_chat_time=VALUES(last_chat_time)",
                message, now));
    }

    public void recordCommand(Player player, String command) {
        lastCommand.put(player.getUniqueId(), command);
        if (!plugin.getConfig().getBoolean("privacy.store-commands", false)) return;
        long now = System.currentTimeMillis();
        async(() -> upsertAction(player.getUniqueId(),
                "INSERT INTO player_info_last_action (uuid, last_command, last_command_time) " +
                        "VALUES (?, ?, ?) ON DUPLICATE KEY UPDATE " +
                        "last_command=VALUES(last_command), last_command_time=VALUES(last_command_time)",
                command, now));
    }

    private void upsertAction(UUID uuid, String sql, Object... params) {
        try (Connection c = ds.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, uuid.toString());
            for (int i = 0; i < params.length; i++) ps.setObject(i + 2, params[i]);
            ps.executeUpdate();
        } catch (SQLException e) {
            plugin.getLogger().log(Level.WARNING, "Last-Action-Upsert fehlgeschlagen", e);
        }
    }

    // =====================================================================
    // Zugriff für Command (Watch)
    // =====================================================================

    public InputState getInputState(UUID uuid) { return inputState.get(uuid); }
    public long getSessionStart(UUID uuid) { return sessionStart.getOrDefault(uuid, 0L); }
    public long getLastActive(UUID uuid) { return lastActive.getOrDefault(uuid, 0L); }
    public int getSessionCount(UUID uuid) { return sessionCount.getOrDefault(uuid, 0); }

    // =====================================================================
    // Snapshot – Online
    // =====================================================================

    public Snapshot buildSnapshot(Player p, boolean includeNetwork, boolean includeChat) {
        Snapshot s = new Snapshot(p.getUniqueId(), p.getName(), true);
        long now = System.currentTimeMillis();

        // 1 – Identität & Verbindung
        List<String> identity = new ArrayList<>();
        identity.add("Name: " + p.getName());
        identity.add("DisplayName: " + plain(p.displayName()));
        identity.add("UUID: " + p.getUniqueId());
        identity.add("Online: ja");
        if (includeNetwork) {
            var addr = p.getAddress();
            identity.add("IP/Port: " + (addr != null
                    ? addr.getAddress().getHostAddress() + ":" + addr.getPort() : "n/a"));
            identity.add("Ping: " + p.getPing() + " ms");
            identity.add("Client-Brand: " + (p.getClientBrandName() != null ? p.getClientBrandName() : "unbekannt"));
        } else {
            identity.add("IP/Port: [fehlende Permission]");
            identity.add("Ping: " + p.getPing() + " ms");
        }
        identity.add("Locale: " + p.locale().toString());
        identity.add("Protokollversion: " + p.getProtocolVersion());
        s.addSection("1 – Identität & Verbindung", identity);

        // 2 – Position & Umgebung
        List<String> pos = new ArrayList<>();
        Location loc = p.getLocation();
        World w = p.getWorld();
        pos.add("Welt: " + w.getName() + " (" + w.getEnvironment() + ")");
        pos.add(String.format("Koordinaten: X=%.2f Y=%.2f Z=%.2f  Yaw=%.1f Pitch=%.1f",
                loc.getX(), loc.getY(), loc.getZ(), loc.getYaw(), loc.getPitch()));
        pos.add("Biom: " + w.getBiome(loc).name());
        Location bed = p.getBedSpawnLocation();
        pos.add("Respawn: " + (bed != null
                ? String.format("%.1f/%.1f/%.1f (%s)", bed.getX(), bed.getY(), bed.getZ(),
                bed.getWorld() != null ? bed.getWorld().getName() : "?")
                : "nicht gesetzt"));
        Block below = w.getBlockAt(loc.clone().subtract(0, 1, 0));
        pos.add("Block darunter: " + below.getType().name());
        pos.add("Wetter: " + (w.hasStorm() ? (w.isThundering() ? "Gewitter" : "Regen") : "Klar"));
        s.addSection("2 – Position & Umgebung", pos);

        // 3 – Status & Vitalwerte
        List<String> status = new ArrayList<>();
        AttributeInstance maxHpAttr = p.getAttribute(Attribute.MAX_HEALTH);
        double maxHp = maxHpAttr != null ? maxHpAttr.getValue() : 20.0;
        status.add(String.format("Gesundheit: %.1f / %.1f", p.getHealth(), maxHp));
        status.add(String.format("Hunger: %d  Saturation: %.2f  Exhaustion: %.2f",
                p.getFoodLevel(), p.getSaturation(), p.getExhaustion()));
        status.add(String.format("XP: Level %d  Fortschritt %.3f", p.getLevel(), p.getExp()));
        status.add("Spielmodus: " + p.getGameMode());
        status.add("Luft: " + p.getRemainingAir() + " / " + p.getMaximumAir());
        status.add("Feuer-Ticks: " + p.getFireTicks());
        status.add(String.format("Fallhöhe: %.2f", p.getFallDistance()));
        status.add("Bewegung: fliegt=" + p.isFlying() + " schwimmt=" + p.isSwimming()
                + " sneakt=" + p.isSneaking() + " sprintet=" + p.isSprinting()
                + " reitet=" + p.isInsideVehicle());
        Collection<PotionEffect> effects = p.getActivePotionEffects();
        if (effects.isEmpty()) {
            status.add("Effekte: keine");
        } else {
            StringBuilder sb = new StringBuilder("Effekte: ");
            for (PotionEffect e : effects) {
                sb.append(e.getType().getKey().getKey()).append(" ").append(e.getAmplifier() + 1)
                        .append(" (").append(e.getDuration() / 20).append("s), ");
            }
            sb.setLength(sb.length() - 2);
            status.add(sb.toString());
        }
        s.addSection("3 – Status & Vitalwerte", status);

        // 4 – Inventar & Ausrüstung
        List<String> inv = new ArrayList<>();
        inv.add("Haupthand: " + formatItem(p.getInventory().getItemInMainHand()));
        inv.add("Nebenhand: " + formatItem(p.getInventory().getItemInOffHand()));
        ItemStack[] armor = p.getInventory().getArmorContents(); // boots, leggings, chestplate, helmet
        inv.add("Schuhe: " + formatItem(armor.length > 0 ? armor[0] : null));
        inv.add("Hose: " + formatItem(armor.length > 1 ? armor[1] : null));
        inv.add("Brustplatte: " + formatItem(armor.length > 2 ? armor[2] : null));
        inv.add("Helm: " + formatItem(armor.length > 3 ? armor[3] : null));
        int enderCount = 0;
        for (ItemStack i : p.getEnderChest().getContents()) if (i != null && !i.getType().isAir()) enderCount++;
        inv.add("Endertruhe: " + enderCount + " belegte Slots");
        inv.add("Offenes GUI: " + p.getOpenInventory().getType().name());
        s.addSection("4 – Inventar & Ausrüstung", inv);

        // 5 – Historie & Statistiken
        int blocksPlaced = 0;
        for (Material m : Registry.MATERIAL) {
            if (m.isBlock() && !m.isAir()) {
                blocksPlaced += p.getStatistic(Statistic.USE_ITEM, m);
            }
        }

        List<String> hist = new ArrayList<>();
        hist.add("Erster Join: " + new java.sql.Date(p.getFirstPlayed()));
        hist.add("Letzter Login: " + new java.sql.Date(p.getLastSeen()));
        long ticks = p.getStatistic(Statistic.PLAY_ONE_MINUTE);
        hist.add("Spielzeit: " + formatDuration(ticks * 50L));
        hist.add("Tode: " + p.getStatistic(Statistic.DEATHS)
                + "  Spieler-Kills: " + p.getStatistic(Statistic.PLAYER_KILLS)
                + "  Mob-Kills: " + p.getStatistic(Statistic.MOB_KILLS));
        hist.add("Blöcke abgebaut: " + sumBlockStat(p, Statistic.MINE_BLOCK)
                + "  platziert: " + blocksPlaced);
        hist.add(String.format("Distanz: %.2f Blöcke", sumDistanceCm(p) / 100.0));
        s.addSection("5 – Historie & Statistiken", hist);

        // 6 – Berechtigungen & Moderation
        List<String> perms = new ArrayList<>();
        perms.add("OP: " + p.isOp());
        perms.add("Whitelist: " + p.isWhitelisted());
        BanEntry ban = Bukkit.getBanList(BanList.Type.NAME).getBanEntry(p.getName());
        perms.add("Bann: " + (ban != null ? "ja – " + ban.getReason() : "nein"));
        perms.add("Vanish/Sichtbarkeit: " + (p.isInvisible() ? "versteckt (isInvisible)" : "sichtbar"));
        s.addSection("6 – Berechtigungen & Moderation", perms);

        // 7 – Bewegung: WASD vs. externer Schub
        List<String> move = new ArrayList<>();
        InputState in = inputState.get(p.getUniqueId());
        if (in != null) {
            move.add("WASD: vorw=" + in.forward() + " rück=" + in.backward()
                    + " links=" + in.left() + " rechts=" + in.right()
                    + " jump=" + in.jump() + " sneak=" + in.sneak() + " sprint=" + in.sprint());
        } else {
            move.add("WASD: noch kein InputEvent empfangen");
        }
        var vel = p.getVelocity();
        double horiz = Math.hypot(vel.getX(), vel.getZ()) * 20.0;
        double vert = vel.getY() * 20.0;
        move.add(String.format("Velocity: horizontal=%.2f b/s  vertikal=%.2f b/s", horiz, vert));
        long lastAct = lastActive.getOrDefault(p.getUniqueId(), 0L);
        move.add("Letzte aktive Bewegung: " + (lastAct == 0 ? "n/a" : formatDuration(now - lastAct) + " her"));
        move.add("Wasser/Lava: inWater=" + p.isInWater() + " inLava=" + p.isInLava()
                + " Fahrzeug=" + p.isInsideVehicle());
        boolean externalPush = (in == null || (!in.forward() && !in.backward() && !in.left() && !in.right()))
                && horiz > 0.5;
        move.add("Externer Schub erkannt: " + externalPush);
        s.addSection("7 – Bewegung: WASD-Input vs. externer Schub", move);

        // 8 – Aktuelle Session
        List<String> sess = new ArrayList<>();
        long start = sessionStart.getOrDefault(p.getUniqueId(), now);
        sess.add("Session-Start: " + new java.sql.Date(start));
        sess.add("Session-Dauer: " + formatDuration(now - start));
        sess.add("AFK/Inaktivität: " + formatDuration(now - lastActive.getOrDefault(p.getUniqueId(), now)));
        sess.add("Session-Zähler (Runtime): " + getSessionCount(p.getUniqueId()));
        s.addSection("8 – Aktuelle Session", sess);

        // 9 – Netzwerk & Anti-Cheat
        List<String> net = new ArrayList<>();
        net.add("Packets/s: n/a (ProtocolLib erforderlich)");
        net.add("CPS: n/a (ProtocolLib erforderlich)");
        net.add("Plugin-Channels: " + String.join(", ", p.getListeningPluginChannels()));
        net.add("View-Distance: " + p.getViewDistance()
                + "  Simulation-Distance: " + p.getSimulationDistance());
        net.add("Aktueller Chunk geladen: " + p.getWorld().getChunkAt(loc).isLoaded());
        s.addSection("9 – Netzwerk & Anti-Cheat", net);

        // 10 – Interaktion & Welt-Aktionen
        List<String> inter = new ArrayList<>();
        LastAction la = loadLastAction(p.getUniqueId());
        if (la != null) {
            if (la.lastDamageSource() != null)
                inter.add("Letzter Schaden: " + la.lastDamageSource() + " (" + la.lastDamageAmount()
                        + ") um " + new java.sql.Date(la.lastDamageTime()));
            if (la.lastBrokenBlock() != null)
                inter.add("Letzter abgebauter Block: " + la.lastBrokenBlock() + " um " + new java.sql.Date(la.lastBrokenTime()));
            if (la.lastPlacedBlock() != null)
                inter.add("Letzter platzierter Block: " + la.lastPlacedBlock() + " um " + new java.sql.Date(la.lastPlacedTime()));
            if (la.lastUsedItem() != null)
                inter.add("Letztes Item: " + la.lastUsedItem() + " um " + new java.sql.Date(la.lastUsedTime()));
        } else {
            inter.add("Keine Last-Action-Daten");
        }
        if (includeChat) {
            inter.add("Letzte Chat-Nachricht: " + lastChat.getOrDefault(p.getUniqueId(), "n/a"));
            inter.add("Letzter Befehl: " + lastCommand.getOrDefault(p.getUniqueId(), "n/a"));
        } else {
            inter.add("Chat/Befehl: [fehlende Permission]");
        }
        Block targetBlock = p.getTargetBlockExact(100);
        if (targetBlock != null) {
            inter.add(String.format("Ziel-Block: %s @ %.1f m", targetBlock.getType().name(),
                    loc.distance(targetBlock.getLocation())));
        } else {
            inter.add("Ziel-Block: keiner");
        }
        Entity targetEntity = p.getTargetEntity(100);
        if (targetEntity != null) {
            inter.add(String.format("Ziel-Entity: %s @ %.1f m", targetEntity.getType().name(),
                    loc.distance(targetEntity.getLocation())));
        } else {
            inter.add("Ziel-Entity: keines");
        }
        s.addSection("10 – Interaktion & Welt-Aktionen", inter);

        return s;
    }

    // =====================================================================
    // Snapshot – Offline
    // =====================================================================

    public Snapshot buildOfflineSnapshot(UUID uuid) {
        CoreRow core = loadCore(uuid);
        if (core == null) {
            Snapshot s = new Snapshot(uuid, "unbekannt", false);
            s.addSection("Offline", List.of("Keine gespeicherten Daten für diese UUID."));
            return s;
        }
        Snapshot s = new Snapshot(uuid, core.lastName(), false);

        List<String> identity = new ArrayList<>();
        identity.add("Name: " + core.lastName());
        identity.add("UUID: " + uuid);
        identity.add("Online: nein");
        identity.add("Letzte IP: " + (core.lastLoginIp() != null ? core.lastLoginIp() : "n/a"));
        s.addSection("1 – Identität & Verbindung (Offline)", identity);

        List<String> hist = new ArrayList<>();
        hist.add("Erster Join: " + new java.sql.Date(core.firstPlayed()));
        hist.add("Letzter Login/Logout: " + new java.sql.Date(core.lastSeen()));
        hist.add("Spielzeit: " + formatDuration(core.totalPlaytimeTicks() * 50L));
        hist.add("Session-Zähler: " + core.sessionCount());
        if (core.logoutWorld() != null) {
            hist.add(String.format("Letzte Position: %.2f/%.2f/%.2f (%s)",
                    core.logoutX(), core.logoutY(), core.logoutZ(), core.logoutWorld()));
        }
        s.addSection("5 – Historie & Statistiken (Offline)", hist);

        LastAction la = loadLastAction(uuid);
        List<String> inter = new ArrayList<>();
        if (la != null) {
            if (la.lastDamageSource() != null)
                inter.add("Letzter Schaden: " + la.lastDamageSource() + " (" + la.lastDamageAmount() + ")");
            if (la.lastBrokenBlock() != null)
                inter.add("Letzter abgebauter Block: " + la.lastBrokenBlock());
            if (la.lastPlacedBlock() != null)
                inter.add("Letzter platzierter Block: " + la.lastPlacedBlock());
            if (la.lastChatMessage() != null)
                inter.add("Letzte Chat-Nachricht: " + la.lastChatMessage());
            if (la.lastCommand() != null)
                inter.add("Letzter Befehl: " + la.lastCommand());
        } else {
            inter.add("Keine Last-Action-Daten");
        }
        s.addSection("10 – Interaktion (Offline)", inter);

        s.addSection("Hinweis", List.of(
                "Live-Werte (Position, Ping, WASD, Inventar, Status) sind für Offline-Spieler nicht verfügbar."));
        return s;
    }

    // =====================================================================
    // SQL-Loader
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
            plugin.getLogger().log(Level.WARNING, "loadCore fehlgeschlagen", e);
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
            plugin.getLogger().log(Level.WARNING, "loadLastAction fehlgeschlagen", e);
        }
        return null;
    }

    // =====================================================================
    // Formatierungs-Helfer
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
        if (item == null || item.getType().isAir()) return "Luft";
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
    // Records & Snapshot-Container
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

    /** Geordneter Container für die 12 Sektionen. */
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