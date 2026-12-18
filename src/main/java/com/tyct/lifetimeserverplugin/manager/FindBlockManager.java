package com.tyct.lifetimeserverplugin.manager;

import com.tyct.lifetimeserverplugin.LifetimeServer;
import com.tyct.lifetimeserverplugin.utils.MessageSender;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;

public final class FindBlockManager {
    public static final int MAX_RADIUS = 64;

    private static final int BLOCKS_PER_TICK = 8192;
    private static final int MAX_MARKERS = 262144; // 64^3
    private static final int MARKERS_PER_TICK = 16;
    private static final int PROGRESS_INTERVAL_TICKS = 20;
    private static final long HIGHLIGHT_DURATION_TICKS = 100L;

    private final LifetimeServer plugin;
    private final MessageSender messages;
    private final Map<UUID, Search> searches = new HashMap<>();

    public FindBlockManager(LifetimeServer plugin) {
        this.plugin = plugin;
        this.messages = plugin.getMessageSender();
    }

    public void search(Player player, int radius, Material material) {
        stopSearch(player.getUniqueId());

        Search search = new Search(player, radius, material);
        searches.put(player.getUniqueId(), search);
        search.task = plugin.getServer().getScheduler().runTaskTimer(
                plugin, () -> scanBatch(search), 1L, 1L);
        messages.send(player, "findblock.searching",
                "&7Searching a radius of &f{radius}&7 for &f{block}&7...",
                Map.of("radius", Integer.toString(radius),
                        "block", material.name().toLowerCase(Locale.ROOT)));
    }

    public void onPlayerQuit(Player player) {
        stopSearch(player.getUniqueId());
    }

    public void close() {
        for (UUID playerId : List.copyOf(searches.keySet())) {
            stopSearch(playerId);
        }
    }

    private void scanBatch(Search search) {
        if (!search.player.isOnline() || searches.get(search.player.getUniqueId()) != search) {
            stopSearch(search.player.getUniqueId());
            return;
        }

        int processed = 0;
        while (processed < BLOCKS_PER_TICK && search.hasRow) {
            int blockX = search.centerX + search.xOffset;
            int blockY = search.centerY + search.yOffset;
            int blockZ = search.centerZ + search.zOffset;
            if (search.world.getBlockAt(blockX, blockY, blockZ).getType() == search.material) {
                search.matchCount++;
                if (search.matches.size() < MAX_MARKERS) {
                    search.matches.add(new BlockCoordinate(blockX, blockY, blockZ));
                }
            }

            search.scanned++;
            processed++;
            search.zOffset++;
            if (search.zOffset > search.rowZLimit) {
                search.yOffset++;
                search.advanceToNextRow();
            }
        }

        search.ticksSinceProgress++;
        if (search.ticksSinceProgress >= PROGRESS_INTERVAL_TICKS && search.hasRow) {
            search.ticksSinceProgress = 0;
            int percent = (int) Math.min(99, search.scanned * 100 / search.totalBlocks);
            search.player.sendActionBar(messages.component(
                    search.player, "findblock.progress",
                    "&7Searching: &f{percent}% complete",
                    Map.of("percent", Integer.toString(percent))));
        }

        if (!search.hasRow) {
            beginHighlighting(search);
        }
    }

    private void beginHighlighting(Search search) {
        if (search.task != null) {
            search.task.cancel();
            search.task = null;
        }

        if (search.matches.isEmpty()) {
            searches.remove(search.player.getUniqueId(), search);
            sendResult(search);
            return;
        }

        search.task = plugin.getServer().getScheduler().runTaskTimer(
                plugin, () -> highlightBatch(search), 1L, 1L);
    }

    private void highlightBatch(Search search) {
        if (!search.player.isOnline() || searches.get(search.player.getUniqueId()) != search) {
            stopSearch(search.player.getUniqueId());
            return;
        }

        int end = Math.min(search.highlightedCount + MARKERS_PER_TICK, search.matches.size());
        while (search.highlightedCount < end) {
            BlockCoordinate coordinate = search.matches.get(search.highlightedCount++);
            BlockDisplay marker = search.world.spawn(
                    new Location(search.world, coordinate.x(), coordinate.y(), coordinate.z()),
                    BlockDisplay.class);
            marker.setBlock(search.material.createBlockData());
            marker.setGlowing(true);
            marker.setPersistent(false);
            search.markers.add(marker);
        }

        if (search.highlightedCount < search.matches.size()) {
            int percent = search.highlightedCount * 100 / search.matches.size();
            search.player.sendActionBar(messages.component(
                    search.player, "findblock.highlight-progress",
                    "&7Showing highlights: &f{percent}%",
                    Map.of("percent", Integer.toString(percent))));
            return;
        }

        if (search.task != null) {
            search.task.cancel();
            search.task = null;
        }
        sendResult(search);
        search.task = plugin.getServer().getScheduler().runTaskLater(
                plugin, () -> stopSearch(search.player.getUniqueId()), HIGHLIGHT_DURATION_TICKS);
    }

    private void sendResult(Search search) {
        if (!search.player.isOnline()) {
            return;
        }
        if (search.matchCount > MAX_MARKERS) {
            messages.send(search.player, "findblock.complete-limited",
                    "&aFound &f{count} &ablock(s). Highlighted &f{highlighted}&a of them for 5 seconds.",
                    Map.of("count", Integer.toString(search.matchCount),
                            "highlighted", Integer.toString(search.highlightedCount)));
            return;
        }
        messages.send(search.player, "findblock.complete",
                "&aFound &f{count} &ablock(s). Highlighting them for 5 seconds.",
                Map.of("count", Integer.toString(search.matchCount)));
    }

    private void stopSearch(UUID playerId) {
        Search search = searches.remove(playerId);
        if (search == null) {
            return;
        }
        if (search.task != null) {
            search.task.cancel();
        }
        for (BlockDisplay marker : search.markers) {
            if (marker.isValid()) {
                marker.remove();
            }
        }
    }

    private record BlockCoordinate(int x, int y, int z) {}

    private static final class Search {
        private final Player player;
        private final World world;
        private final Material material;
        private final int radius;
        private final int centerX;
        private final int centerY;
        private final int centerZ;
        private final int minimumYOffset;
        private final int maximumYOffset;
        private final long totalBlocks;
        private final List<BlockCoordinate> matches = new ArrayList<>();
        private final List<BlockDisplay> markers = new ArrayList<>();
        private int xOffset;
        private int yOffset;
        private int zOffset;
        private int rowZLimit;
        private long scanned;
        private int matchCount;
        private int highlightedCount;
        private int ticksSinceProgress;
        private boolean hasRow;
        private BukkitTask task;

        private Search(Player player, int radius, Material material) {
            this.player = player;
            this.world = player.getWorld();
            this.material = material;
            this.radius = radius;
            Location location = player.getLocation();
            this.centerX = location.getBlockX();
            this.centerY = location.getBlockY();
            this.centerZ = location.getBlockZ();
            this.minimumYOffset = Math.max(-radius, world.getMinHeight() - centerY);
            this.maximumYOffset = Math.min(radius, world.getMaxHeight() - 1 - centerY);
            this.totalBlocks = countBlocks();
            this.xOffset = -radius;
            this.yOffset = minimumYOffset;
            advanceToNextRow();
        }

        private long countBlocks() {
            long count = 0;
            int radiusSquared = radius * radius;
            for (int x = -radius; x <= radius; x++) {
                for (int y = minimumYOffset; y <= maximumYOffset; y++) {
                    int remaining = radiusSquared - x * x - y * y;
                    if (remaining >= 0) {
                        count += 2L * (int) Math.sqrt(remaining) + 1;
                    }
                }
            }
            return count;
        }

        private void advanceToNextRow() {
            int radiusSquared = radius * radius;
            while (xOffset <= radius) {
                while (yOffset <= maximumYOffset) {
                    int remaining = radiusSquared - xOffset * xOffset - yOffset * yOffset;
                    if (remaining >= 0) {
                        rowZLimit = (int) Math.sqrt(remaining);
                        zOffset = -rowZLimit;
                        hasRow = true;
                        return;
                    }
                    yOffset++;
                }
                xOffset++;
                yOffset = minimumYOffset;
            }
            hasRow = false;
        }
    }
}
