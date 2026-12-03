package com.tyct.lifetimeserverplugin.orewatch;

import java.io.File;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.logging.Level;
import java.util.logging.Logger;

public final class OreWatchDatabase implements AutoCloseable {
    private static final String INSERT_VEIN = """
            INSERT INTO ore_veins (
                player_uuid, player_name, ts, world, x_first, y_first, z_first,
                ore, deepslate, count, tool_enchant, min_fortune_count,
                max_fortune_count, vein_size, vein_truncated, vein_exposed_air,
                vein_exposed_fluid, same_ore_streak, blocks_since_last_ore,
                time_since_last_ore, last_vein_same_as_this_vein, turn_angle,
                turned_toward, vein_score, suspicion_value
            ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            """;

    private final Connection connection;
    private final ExecutorService executor;
    private final Logger logger;

    public OreWatchDatabase(File file, Logger logger) throws SQLException {
        this.logger = logger;
        File parent = file.getParentFile();
        if (parent != null && !parent.exists() && !parent.mkdirs()) {
            throw new SQLException("Could not create database directory: " + parent);
        }
        connection = DriverManager.getConnection("jdbc:sqlite:" + file.getAbsolutePath());
        try {
            initializeSchema();
        } catch (SQLException exception) {
            connection.close();
            throw exception;
        }
        executor = Executors.newSingleThreadExecutor(task -> {
            Thread thread = new Thread(task, "LifetimeServer-OreWatch-DB");
            thread.setDaemon(true);
            return thread;
        });
    }

    public List<PlayerState> loadPlayerStates() throws SQLException {
        List<PlayerState> states = new ArrayList<>();
        try (Statement statement = connection.createStatement();
                ResultSet rows = statement.executeQuery(
                        """
                        SELECT s.player_uuid, s.score, s.level, s.updated,
                               (SELECT v.ore FROM ore_veins v
                                WHERE v.player_uuid = s.player_uuid
                                ORDER BY v.id DESC LIMIT 1) AS last_ore,
                               (SELECT v.same_ore_streak FROM ore_veins v
                                WHERE v.player_uuid = s.player_uuid
                                ORDER BY v.id DESC LIMIT 1) AS same_ore_streak
                        FROM ore_player_state s
                        """)) {
            while (rows.next()) {
                states.add(new PlayerState(
                        UUID.fromString(rows.getString("player_uuid")),
                        rows.getDouble("score"),
                        rows.getInt("level"),
                        rows.getLong("updated"),
                        rows.getString("last_ore"),
                        rows.getInt("same_ore_streak")));
            }
        }
        return states;
    }

    public CompletableFuture<Void> saveVein(
            OreVeinRecord record, double score, int level, long updated) {
        return submit(() -> {
            connection.setAutoCommit(false);
            try {
                try (PreparedStatement insert = connection.prepareStatement(INSERT_VEIN)) {
                    bindVein(insert, record);
                    insert.executeUpdate();
                }
                try (PreparedStatement upsert = connection.prepareStatement("""
                        INSERT INTO ore_player_state (player_uuid, score, level, updated, last_alert)
                        VALUES (?, ?, ?, ?, 0)
                        ON CONFLICT(player_uuid) DO UPDATE SET
                            score = excluded.score,
                            level = excluded.level,
                            updated = excluded.updated
                        """)) {
                    upsert.setString(1, record.playerUuid().toString());
                    upsert.setDouble(2, score);
                    upsert.setInt(3, level);
                    upsert.setLong(4, updated);
                    upsert.executeUpdate();
                }
                connection.commit();
            } catch (SQLException exception) {
                connection.rollback();
                throw exception;
            } finally {
                connection.setAutoCommit(true);
            }
            return null;
        });
    }

    public CompletableFuture<List<PlayerSummary>> topPlayers(int limit) {
        return submit(() -> {
            List<PlayerSummary> players = new ArrayList<>();
            try (PreparedStatement query = connection.prepareStatement("""
                    SELECT s.player_uuid, s.score, s.level, s.updated,
                           COALESCE((
                               SELECT v.player_name FROM ore_veins v
                               WHERE v.player_uuid = s.player_uuid
                               ORDER BY v.ts DESC LIMIT 1
                           ), s.player_uuid) AS player_name
                    FROM ore_player_state s
                    ORDER BY s.score DESC
                    LIMIT ?
                    """)) {
                query.setInt(1, limit);
                try (ResultSet rows = query.executeQuery()) {
                    while (rows.next()) {
                        players.add(new PlayerSummary(
                                UUID.fromString(rows.getString("player_uuid")),
                                rows.getString("player_name"),
                                rows.getDouble("score"),
                                rows.getInt("level"),
                                rows.getLong("updated")));
                    }
                }
            }
            return players;
        });
    }

    public CompletableFuture<PlayerReport> playerReport(String nameOrUuid) {
        return submit(() -> {
            UUID uuid = parseUuid(nameOrUuid);
            String lookup = uuid == null ? nameOrUuid : uuid.toString();
            PlayerSummary player = null;
            try (PreparedStatement query = connection.prepareStatement("""
                    SELECT s.player_uuid, s.score, s.level, s.updated,
                           COALESCE((
                               SELECT v.player_name FROM ore_veins v
                               WHERE v.player_uuid = s.player_uuid
                               ORDER BY v.ts DESC LIMIT 1
                           ), s.player_uuid) AS player_name
                    FROM ore_player_state s
                    WHERE (? = s.player_uuid OR s.player_uuid IN (
                        SELECT player_uuid FROM ore_veins
                        WHERE player_name = ? COLLATE NOCASE
                    ))
                    LIMIT 1
                    """)) {
                query.setString(1, lookup);
                query.setString(2, lookup);
                try (ResultSet rows = query.executeQuery()) {
                    if (rows.next()) {
                        player = new PlayerSummary(
                                UUID.fromString(rows.getString("player_uuid")),
                                rows.getString("player_name"),
                                rows.getDouble("score"),
                                rows.getInt("level"),
                                rows.getLong("updated"));
                    }
                }
            }
            if (player == null) {
                return null;
            }

            List<VeinSummary> veins = new ArrayList<>();
            try (PreparedStatement query = connection.prepareStatement("""
                    SELECT ts, world, x_first, y_first, z_first, ore, count,
                           suspicion_value, vein_score, vein_exposed_air,
                           vein_exposed_fluid, vein_size, same_ore_streak,
                           blocks_since_last_ore, turn_angle, turned_toward
                    FROM ore_veins WHERE player_uuid = ?
                    ORDER BY ts DESC LIMIT 10
                    """)) {
                query.setString(1, player.uuid().toString());
                try (ResultSet rows = query.executeQuery()) {
                    while (rows.next()) {
                        veins.add(new VeinSummary(
                                rows.getLong("ts"),
                                rows.getString("world"),
                                rows.getInt("x_first"),
                                rows.getInt("y_first"),
                                rows.getInt("z_first"),
                                rows.getString("ore"),
                                rows.getInt("count"),
                                rows.getDouble("vein_score"),
                                rows.getDouble("suspicion_value"),
                                rows.getInt("vein_exposed_air") == 1,
                                rows.getInt("vein_exposed_fluid") == 1,
                                rows.getInt("vein_size"),
                                rows.getInt("same_ore_streak"),
                                rows.getInt("blocks_since_last_ore"),
                                rows.getDouble("turn_angle"),
                                rows.getInt("turned_toward") == 1));
                    }
                }
            }
            List<ReviewEntry> reviews = new ArrayList<>();
            try (PreparedStatement query = connection.prepareStatement("""
                    SELECT status, reviewer, note, ts FROM ore_review
                    WHERE player_uuid = ? ORDER BY ts DESC LIMIT 5
                    """)) {
                query.setString(1, player.uuid().toString());
                try (ResultSet rows = query.executeQuery()) {
                    while (rows.next()) {
                        reviews.add(new ReviewEntry(
                                rows.getString("status"),
                                rows.getString("reviewer"),
                                rows.getString("note"),
                                rows.getLong("ts")));
                    }
                }
            }
            return new PlayerReport(player, veins, reviews);
        });
    }

    public CompletableFuture<Void> addReview(
            UUID playerUuid, String status, String reviewer, String note, long timestamp) {
        return submit(() -> {
            try (PreparedStatement insert = connection.prepareStatement("""
                    INSERT INTO ore_review (player_uuid, status, reviewer, note, ts)
                    VALUES (?, ?, ?, ?, ?)
                    """)) {
                insert.setString(1, playerUuid.toString());
                insert.setString(2, status);
                insert.setString(3, reviewer);
                insert.setString(4, note);
                insert.setLong(5, timestamp);
                insert.executeUpdate();
            }
            return null;
        });
    }

    @Override
    public void close() {
        executor.shutdown();
        try {
            executor.awaitTermination(Long.MAX_VALUE, java.util.concurrent.TimeUnit.NANOSECONDS);
            connection.close();
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            logger.log(Level.SEVERE, "Interrupted while closing Ore Watch database.", exception);
            try {
                connection.close();
            } catch (SQLException closeException) {
                logger.log(Level.SEVERE, "Could not close Ore Watch database.", closeException);
            }
        } catch (SQLException exception) {
            logger.log(Level.SEVERE, "Could not close Ore Watch database.", exception);
        }
    }

    private void initializeSchema() throws SQLException {
        try (Statement statement = connection.createStatement()) {
            int currentVersion;
            try (ResultSet result = statement.executeQuery("PRAGMA user_version")) {
                currentVersion = result.next() ? result.getInt(1) : 0;
            }
            if (currentVersion > 1) {
                throw new SQLException("Ore Watch database schema version is newer than supported.");
            }
            statement.execute("""
                    CREATE TABLE IF NOT EXISTS ore_veins (
                        id INTEGER PRIMARY KEY,
                        player_uuid TEXT NOT NULL,
                        player_name TEXT NOT NULL,
                        ts INTEGER NOT NULL,
                        world TEXT,
                        x_first INTEGER,
                        y_first INTEGER,
                        z_first INTEGER,
                        ore TEXT NOT NULL,
                        deepslate INTEGER CHECK (deepslate IN (0,1)),
                        count INTEGER NOT NULL,
                        tool_enchant TEXT,
                        min_fortune_count INTEGER,
                        max_fortune_count INTEGER,
                        vein_size INTEGER,
                        vein_truncated INTEGER CHECK (vein_truncated IN (0,1)),
                        vein_exposed_air INTEGER CHECK (vein_exposed_air IN (0,1)),
                        vein_exposed_fluid INTEGER CHECK (vein_exposed_fluid IN (0,1)),
                        same_ore_streak INTEGER,
                        blocks_since_last_ore INTEGER,
                        time_since_last_ore INTEGER,
                        last_vein_same_as_this_vein INTEGER CHECK (last_vein_same_as_this_vein IN (0,1)),
                        turn_angle REAL,
                        turned_toward INTEGER CHECK (turned_toward IN (0,1)),
                        vein_score REAL,
                        suspicion_value REAL
                    )
                    """);
            statement.execute("""
                    CREATE TABLE IF NOT EXISTS ore_player_state (
                        player_uuid TEXT PRIMARY KEY,
                        score REAL,
                        level INTEGER,
                        updated INTEGER,
                        last_alert INTEGER
                    )
                    """);
            statement.execute("""
                    CREATE TABLE IF NOT EXISTS ore_review (
                        player_uuid TEXT,
                        status TEXT,
                        reviewer TEXT,
                        note TEXT,
                        ts INTEGER
                    )
                    """);
            statement.execute("CREATE INDEX IF NOT EXISTS idx_ore_player_ts ON ore_veins(player_uuid, ts)");
            statement.execute("CREATE INDEX IF NOT EXISTS idx_ore_ts ON ore_veins(ts)");
            statement.execute("CREATE INDEX IF NOT EXISTS idx_review_player ON ore_review(player_uuid, ts)");
            statement.execute("PRAGMA user_version = 1");
        }
    }

    private <T> CompletableFuture<T> submit(SqlTask<T> task) {
        CompletableFuture<T> future = CompletableFuture.supplyAsync(() -> {
            try {
                return task.run();
            } catch (SQLException exception) {
                throw new java.util.concurrent.CompletionException(exception);
            }
        }, executor);
        future.whenComplete((ignored, error) -> {
            if (error != null) {
                logger.log(Level.SEVERE, "Ore Watch database operation failed.", error);
            }
        });
        return future;
    }

    private static void bindVein(PreparedStatement insert, OreVeinRecord record) throws SQLException {
        insert.setString(1, record.playerUuid().toString());
        insert.setString(2, record.playerName());
        insert.setLong(3, record.timestamp());
        insert.setString(4, record.world());
        insert.setInt(5, record.x());
        insert.setInt(6, record.y());
        insert.setInt(7, record.z());
        insert.setString(8, record.ore().name());
        insert.setInt(9, record.deepslate() ? 1 : 0);
        insert.setInt(10, record.count());
        insert.setString(11, record.toolEnchant());
        insert.setInt(12, record.minimumDrops());
        insert.setInt(13, record.maximumDrops());
        insert.setInt(14, record.veinSize());
        insert.setInt(15, record.veinTruncated() ? 1 : 0);
        insert.setInt(16, record.exposedAir() ? 1 : 0);
        insert.setInt(17, record.exposedFluid() ? 1 : 0);
        insert.setInt(18, record.sameOreStreak());
        insert.setInt(19, record.blocksSinceLastOre());
        if (record.timeSinceLastOre() == null) {
            insert.setNull(20, java.sql.Types.INTEGER);
        } else {
            insert.setInt(20, record.timeSinceLastOre());
        }
        insert.setInt(21, record.lastVeinSameAsThisVein() ? 1 : 0);
        insert.setDouble(22, record.turnAngle());
        insert.setInt(23, record.turnedToward() ? 1 : 0);
        insert.setDouble(24, record.veinScore());
        insert.setDouble(25, record.suspicionValue());
    }

    private static UUID parseUuid(String value) {
        try {
            return UUID.fromString(value);
        } catch (IllegalArgumentException exception) {
            return null;
        }
    }

    @FunctionalInterface
    private interface SqlTask<T> {
        T run() throws SQLException;
    }

    public record PlayerState(
            UUID uuid, double score, int level, long updated, String lastOre, int sameOreStreak) {}

    public record PlayerSummary(UUID uuid, String name, double score, int level, long updated) {}

    public record VeinSummary(
            long timestamp,
            String world,
            int x,
            int y,
            int z,
            String ore,
            int count,
            double veinScore,
            double suspicionValue,
            boolean exposedAir,
            boolean exposedFluid,
            int veinSize,
            int sameOreStreak,
            int blocksSinceLastOre,
            double turnAngle,
            boolean turnedToward) {}

    public record ReviewEntry(String status, String reviewer, String note, long timestamp) {}

    public record PlayerReport(
            PlayerSummary player, List<VeinSummary> veins, List<ReviewEntry> reviews) {}
}
