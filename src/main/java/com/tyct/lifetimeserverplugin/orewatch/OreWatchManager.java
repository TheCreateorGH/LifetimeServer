package com.tyct.lifetimeserverplugin.orewatch;

import com.tyct.lifetimeserverplugin.LifetimeServer;
import java.io.File;
import java.sql.SQLException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import org.bukkit.Material;
import org.bukkit.GameMode;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitTask;

public final class OreWatchManager implements AutoCloseable {
    private static final long VEIN_JOIN_WINDOW_MS = 3_000L;
    private static final long VEIN_FINALIZE_TICKS = 100L;
    private static final double VEIN_JOIN_DISTANCE = 6.0;
    private static final long PLACED_BLOCK_TTL_MS = 600_000L;
    private static final int RECENT_BLOCK_LIMIT = 30;
    private static final Set<Material> NATURAL_STONE = Set.of(
            Material.STONE,
            Material.DEEPSLATE,
            Material.GRANITE,
            Material.DIORITE,
            Material.ANDESITE,
            Material.TUFF,

            Material.NETHERRACK,
            Material.BLACKSTONE,
            Material.BASALT
            );
    private final LifetimeServer plugin;
    private final OreWatchDatabase database;
    private final Map<UUID, PlayerState> players = new HashMap<>();
    private final Map<UUID, List<OpenVein>> openVeins = new HashMap<>();
    private final Map<BlockKey, Long> placedBlocks = new HashMap<>();
    private OreWatchScoring.Settings scoringSettings;
    private BukkitTask placedBlockCleanupTask;

    public OreWatchManager(LifetimeServer plugin) throws SQLException {
        this.plugin = plugin;
        database = new OreWatchDatabase(new File(plugin.getDataFolder(), "ore-watch.db"), plugin.getLogger());
        for (OreWatchDatabase.PlayerState saved : database.loadPlayerStates()) {
            PlayerState state = new PlayerState();
            state.score = saved.score();
            state.level = saved.level();
            state.scoreUpdated = saved.updated();
            state.lastFinalizedOre = saved.lastOre() == null
                    ? null
                    : OreType.valueOf(saved.lastOre());
            state.lastObservedOre = state.lastFinalizedOre;
            state.sameOreStreak = saved.sameOreStreak();
            players.put(saved.uuid(), state);
        }
        reloadConfiguration();
        placedBlockCleanupTask = plugin.getServer().getScheduler().runTaskTimer(
                plugin,
                () -> expirePlacedBlocks(System.currentTimeMillis()),
                1_200L,
                1_200L);
    }

    public void reloadConfiguration() {
        ConfigurationSection section = plugin.getConfig().getConfigurationSection("ore-watch.scoring");
        OreWatchScoring.Settings defaults = OreWatchScoring.Settings.defaults();
        Map<OreType, Double> weights = new HashMap<>(defaults.baseWeights());
        if (section != null) {
            ConfigurationSection baseScores = section.getConfigurationSection("base-scores");
            if (baseScores != null) {
                for (OreType ore : OreType.values()) {
                    if (baseScores.contains(ore.name().toLowerCase(java.util.Locale.ROOT))) {
                        weights.put(ore, baseScores.getDouble(ore.name().toLowerCase(java.util.Locale.ROOT)));
                    }
                }
            }
        }
        scoringSettings = new OreWatchScoring.Settings(
                weights,
                getDouble(section, "hidden-multiplier", defaults.hiddenMultiplier()),
                getDouble(section, "turn-multiplier", defaults.turnMultiplier()),
                getDouble(section, "streak-factor-per-ore", defaults.streakFactorPerOre()),
                getDouble(section, "maximum-streak-factor", defaults.maximumStreakFactor()),
                getDouble(section, "half-life-seconds", defaults.halfLifeSeconds()),
                getDouble(section, "turn-threshold-degrees", defaults.turnThresholdDegrees()),
                getDouble(section, "level-two-threshold", defaults.levelTwoThreshold()),
                getDouble(section, "level-three-threshold", defaults.levelThreeThreshold()));
    }

    public void onBlockPlace(BlockPlaceEvent event) {
        Material material = event.getBlockPlaced().getType();
        if (OreType.fromMaterialName(material.name()) != null || NATURAL_STONE.contains(material)) {
            placedBlocks.put(BlockKey.of(event.getBlockPlaced()), System.currentTimeMillis());
        }
    }

    public void onBlockBreak(BlockBreakEvent event) {
        Player player = event.getPlayer();
        if (player.getGameMode() == GameMode.CREATIVE
                || player.getGameMode() == GameMode.SPECTATOR
                || player.isOp()) {
            return;
        }

        Block block = event.getBlock();
        long now = System.currentTimeMillis();
        expirePlacedBlocks(now);
        if (isPlayerPlaced(block, now)) {
            rememberBreak(player, block);
            return;
        }

        PlayerState state = players.computeIfAbsent(player.getUniqueId(), ignored -> new PlayerState());
        double yaw = player.getLocation().getYaw();
        double turnAngle = state.lastBreakYaw == null
                ? 0.0
                : OreWatchRules.yawDelta(state.lastBreakYaw, yaw);
        state.lastBreakYaw = yaw;

        Material material = block.getType();
        if (NATURAL_STONE.contains(material)) {
            state.blocksSinceLastOre++;
            rememberBreak(player, block);
            return;
        }

        OreType ore = OreType.fromMaterialName(material.name());
        if (ore == null) {
            rememberBreak(player, block);
            return;
        }

        int nextStreak = ore == state.lastObservedOre ? state.sameOreStreak + 1 : 1;
        state.sameOreStreak = nextStreak;
        state.lastObservedOre = ore;

        Integer timeSinceLastOre = state.lastOreBlockTime == 0
                ? null
                : (int) Math.min(300L, Math.max(0L, (now - state.lastOreBlockTime) / 1000L));
        state.lastOreBlockTime = now;
        BlockKey position = BlockKey.of(block);
        OpenVein vein = findJoinableVein(player.getUniqueId(), ore, position, now);
        if (vein == null) {
            vein = createVein(
                    player, block, ore, now, turnAngle, timeSinceLastOre, nextStreak, state);
            openVeins.computeIfAbsent(player.getUniqueId(), ignored -> new ArrayList<>()).add(vein);
        } else {
            vein.count++;
            vein.sameOreStreak = nextStreak;
            vein.brokenBlocks.add(position);
            vein.lastBreak = now;
            scheduleFinalization(vein);
        }
        state.blocksSinceLastOre = 0;
        rememberBreak(player, block);
    }

    public CompletableFuture<List<OreWatchDatabase.PlayerSummary>> topPlayers(int limit) {
        return database.topPlayers(limit);
    }

    public CompletableFuture<OreWatchDatabase.PlayerReport> playerReport(String nameOrUuid) {
        return database.playerReport(nameOrUuid);
    }

    public CompletableFuture<Boolean> review(
            String nameOrUuid, String status, String reviewer, String note) {
        return database.playerReport(nameOrUuid).thenCompose(report -> {
            if (report == null) {
                return CompletableFuture.completedFuture(false);
            }
            return database.addReview(
                    report.player().uuid(), status, reviewer, note, System.currentTimeMillis())
                    .thenApply(ignored -> true);
        });
    }

    @Override
    public void close() {
        for (List<OpenVein> veins : List.copyOf(openVeins.values())) {
            for (OpenVein vein : List.copyOf(veins)) {
                finalizeVein(vein);
            }
        }
        if (placedBlockCleanupTask != null) {
            placedBlockCleanupTask.cancel();
            placedBlockCleanupTask = null;
        }
        database.close();
    }

    private OpenVein createVein(
            Player player,
            Block block,
            OreType ore,
            long now,
            double turnAngle,
            Integer timeSinceLastOre,
            int sameOreStreak,
            PlayerState state) {
        ItemStack tool = player.getInventory().getItemInMainHand();
        int silkLevel = tool.getEnchantmentLevel(Enchantment.SILK_TOUCH);
        int fortuneLevel = tool.getEnchantmentLevel(Enchantment.FORTUNE);
        String enchant;
        int minimumDrops;
        int maximumDrops;
        if (silkLevel > 0) {
            enchant = "SILK_TOUCH";
            minimumDrops = 1;
            maximumDrops = 1;
        } else {
            enchant = fortuneLevel > 0 && ore.supportsFortune()
                    ? "FORTUNE_" + Math.min(3, fortuneLevel)
                    : "NONE";
            int fortuneMultiplier = fortuneLevel > 0 && ore.supportsFortune()
                    ? Math.min(3, fortuneLevel) + 1
                    : 1;
            minimumDrops = ore.minimumDropsPerBlock();
            maximumDrops = ore.maximumDropsPerBlock() * fortuneMultiplier;
        }
        VeinScan scan = scanVein(block, ore, state.recentBreaks);
        BlockKey first = BlockKey.of(block);
        OpenVein vein = new OpenVein(
                player.getUniqueId(),
                player.getName(),
                block.getWorld(),
                first,
                ore,
                now,
                materialIsDeepslate(block.getType()),
                enchant,
                minimumDrops,
                maximumDrops,
                scan.size(),
                scan.truncated(),
                scan.exposedAir(),
                scan.exposedFluid(),
                state.blocksSinceLastOre,
                timeSinceLastOre,
                sameOreStreak,
                turnAngle);
        vein.brokenBlocks.add(first);
        scheduleFinalization(vein);
        return vein;
    }

    private OpenVein findJoinableVein(UUID playerId, OreType ore, BlockKey block, long now) {
        List<OpenVein> veins = openVeins.get(playerId);
        if (veins == null) {
            return null;
        }
        OpenVein best = null;
        double nearestDistance = Double.MAX_VALUE;
        for (OpenVein candidate : veins) {
            if (!candidate.world.getUID().equals(block.worldUuid)
                    || candidate.ore != ore
                    || now - candidate.lastBreak > VEIN_JOIN_WINDOW_MS
                    || !OreWatchRules.joinsVein(
                            block.x, block.y, block.z, now,
                            candidate.brokenBlocks.stream()
                                    .map(coordinate -> new OreWatchRules.Coordinate(
                                            coordinate.x(), coordinate.y(), coordinate.z()))
                                    .toList(),
                            candidate.lastBreak, VEIN_JOIN_WINDOW_MS, VEIN_JOIN_DISTANCE)) {
                continue;
            }
            double distance = candidate.brokenBlocks.stream()
                    .mapToDouble(coordinate -> coordinate.distanceSquared(block))
                    .min()
                    .orElse(Double.MAX_VALUE);
            if (distance < nearestDistance) {
                best = candidate;
                nearestDistance = distance;
            }
        }
        return best;
    }

    private void scheduleFinalization(OpenVein vein) {
        if (vein.finalizationTask != null) {
            vein.finalizationTask.cancel();
        }
        vein.finalizationTask = plugin.getServer().getScheduler().runTaskLater(
                plugin, () -> finalizeVein(vein), VEIN_FINALIZE_TICKS);
    }

    private void finalizeVein(OpenVein vein) {
        if (vein.finalizationTask != null) {
            vein.finalizationTask.cancel();
            vein.finalizationTask = null;
        }
        List<OpenVein> veins = openVeins.get(vein.playerUuid);
        if (veins == null || !veins.remove(vein)) {
            return;
        }
        if (veins.isEmpty()) {
            openVeins.remove(vein.playerUuid);
        }

        PlayerState state = playerState(vein.playerUuid);
        long now = System.currentTimeMillis();
        boolean lastSame = state.lastFinalizedOre == vein.ore;
        boolean hidden = !vein.exposedAir && !vein.exposedFluid;
        boolean turnedToward = vein.turnAngle >= scoringSettings.turnThresholdDegrees();
        OreWatchScoring.Result score = OreWatchScoring.score(
                scoringSettings,
                vein.ore,
                hidden,
                turnedToward,
                vein.blocksSinceLastOre,
                vein.sameOreStreak,
                state.score,
                state.scoreUpdated,
                now);
        OreVeinRecord record = new OreVeinRecord(
                vein.playerUuid,
                vein.playerName,
                vein.timestamp,
                vein.world.getName(),
                vein.firstBlock.x,
                vein.firstBlock.y,
                vein.firstBlock.z,
                vein.ore,
                vein.deepslate,
                vein.count,
                vein.toolEnchant,
                vein.minimumDropsPerBlock * vein.count,
                vein.maximumDropsPerBlock * vein.count,
                vein.veinSize,
                vein.truncated,
                vein.exposedAir,
                vein.exposedFluid,
                vein.sameOreStreak,
                vein.blocksSinceLastOre,
                vein.timeSinceLastOre,
                lastSame,
                vein.turnAngle,
                turnedToward,
                score.veinScore(),
                score.rollingScore());
        state.score = score.rollingScore();
        state.level = score.level();
        state.scoreUpdated = now;
        state.lastFinalizedOre = vein.ore;
        database.saveVein(record, state.score, state.level, now);
    }

    private VeinScan scanVein(Block origin, OreType ore, Deque<BlockKey> playerBreaks) {
        Set<OreWatchRules.Coordinate> playerBroken = new HashSet<>();
        for (BlockKey key : playerBreaks) {
            playerBroken.add(new OreWatchRules.Coordinate(key.x, key.y, key.z));
        }
        OreWatchRules.Coordinate start =
                new OreWatchRules.Coordinate(origin.getX(), origin.getY(), origin.getZ());
        OreVeinScanner.Result result = OreVeinScanner.scan(
                start,
                ore,
                playerBroken,
                coordinate -> {
                    Block block = origin.getWorld().getBlockAt(
                            coordinate.x(), coordinate.y(), coordinate.z());
                    Material type = block.getType();
                    return new OreVeinScanner.BlockInfo(
                            type.name(), type.isAir(), block.isLiquid());
                });
        return new VeinScan(
                result.size(), result.truncated(), result.exposedAir(), result.exposedFluid());
    }

    private PlayerState playerState(UUID playerId) {
        return players.computeIfAbsent(playerId, ignored -> new PlayerState());
    }

    private void rememberBreak(Player player, Block block) {
        PlayerState state = playerState(player.getUniqueId());
        BlockKey key = BlockKey.of(block);
        state.recentBreaks.addLast(key);
        while (state.recentBreaks.size() > RECENT_BLOCK_LIMIT) {
            state.recentBreaks.removeFirst();
        }
        placedBlocks.remove(key);
    }

    private boolean isPlayerPlaced(Block block, long now) {
        Long placedAt = placedBlocks.get(BlockKey.of(block));
        return placedAt != null && now - placedAt <= PLACED_BLOCK_TTL_MS;
    }

    private void expirePlacedBlocks(long now) {
        placedBlocks.values().removeIf(placedAt -> now - placedAt > PLACED_BLOCK_TTL_MS);
    }

    private static double getDouble(
            ConfigurationSection section, String path, double fallback) {
        return section != null && section.contains(path) ? section.getDouble(path) : fallback;
    }

    private static boolean materialIsDeepslate(Material material) {
        return OreType.isDeepslateName(material.name());
    }

    private static final class PlayerState {
        private final Deque<BlockKey> recentBreaks = new ArrayDeque<>();
        private Double lastBreakYaw;
        private long lastOreBlockTime;
        private long scoreUpdated;
        private int blocksSinceLastOre;
        private int sameOreStreak;
        private int level;
        private double score;
        private OreType lastObservedOre;
        private OreType lastFinalizedOre;
    }

    private static final class OpenVein {
        private final UUID playerUuid;
        private final String playerName;
        private final World world;
        private final BlockKey firstBlock;
        private final OreType ore;
        private final long timestamp;
        private final boolean deepslate;
        private final String toolEnchant;
        private final int minimumDropsPerBlock;
        private final int maximumDropsPerBlock;
        private final int veinSize;
        private final boolean truncated;
        private final boolean exposedAir;
        private final boolean exposedFluid;
        private final int blocksSinceLastOre;
        private final Integer timeSinceLastOre;
        private final double turnAngle;
        private final List<BlockKey> brokenBlocks = new ArrayList<>();
        private long lastBreak;
        private int count = 1;
        private int sameOreStreak;
        private BukkitTask finalizationTask;

        private OpenVein(
                UUID playerUuid,
                String playerName,
                World world,
                BlockKey firstBlock,
                OreType ore,
                long timestamp,
                boolean deepslate,
                String toolEnchant,
                int minimumDropsPerBlock,
                int maximumDropsPerBlock,
                int veinSize,
                boolean truncated,
                boolean exposedAir,
                boolean exposedFluid,
                int blocksSinceLastOre,
                Integer timeSinceLastOre,
                int sameOreStreak,
                double turnAngle) {
            this.playerUuid = playerUuid;
            this.playerName = playerName;
            this.world = world;
            this.firstBlock = firstBlock;
            this.ore = ore;
            this.timestamp = timestamp;
            this.lastBreak = timestamp;
            this.deepslate = deepslate;
            this.toolEnchant = toolEnchant;
            this.minimumDropsPerBlock = minimumDropsPerBlock;
            this.maximumDropsPerBlock = maximumDropsPerBlock;
            this.veinSize = veinSize;
            this.truncated = truncated;
            this.exposedAir = exposedAir;
            this.exposedFluid = exposedFluid;
            this.blocksSinceLastOre = blocksSinceLastOre;
            this.timeSinceLastOre = timeSinceLastOre;
            this.sameOreStreak = sameOreStreak;
            this.turnAngle = turnAngle;
        }
    }

    private record VeinScan(int size, boolean truncated, boolean exposedAir, boolean exposedFluid) {}

    private record BlockKey(UUID worldUuid, int x, int y, int z) {
        private static BlockKey of(Block block) {
            return new BlockKey(
                    block.getWorld().getUID(), block.getX(), block.getY(), block.getZ());
        }

        private double distanceSquared(BlockKey other) {
            long dx = (long) x - other.x;
            long dy = (long) y - other.y;
            long dz = (long) z - other.z;
            return dx * dx + dy * dy + dz * dz;
        }
    }
}
