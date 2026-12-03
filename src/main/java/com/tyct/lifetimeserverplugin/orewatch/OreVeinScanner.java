package com.tyct.lifetimeserverplugin.orewatch;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

public final class OreVeinScanner {
    private static final int[][] FACES = {
            {0, 1, 0}, {0, -1, 0}, {0, 0, -1},
            {0, 0, 1}, {1, 0, 0}, {-1, 0, 0}
    };

    private OreVeinScanner() {}

    public static Result scan(
            OreWatchRules.Coordinate origin,
            OreType ore,
            Set<OreWatchRules.Coordinate> playerBrokenBlocks,
            Function<OreWatchRules.Coordinate, BlockInfo> blockLookup) {
        Set<OreWatchRules.Coordinate> visited = new HashSet<>();
        ArrayDeque<OreWatchRules.Coordinate> queue = new ArrayDeque<>();
        Map<OreWatchRules.Coordinate, BlockInfo> cache = new HashMap<>();
        queue.add(origin);
        boolean truncated = false;
        boolean exposedAir = false;
        boolean exposedFluid = false;
        while (!queue.isEmpty()) {
            OreWatchRules.Coordinate current = queue.removeFirst();
            if (visited.contains(current) || typeAt(current, cache, blockLookup) != ore) {
                continue;
            }
            if (visited.size() == OreWatchRules.MAX_VEIN_SIZE) {
                truncated = true;
                break;
            }
            visited.add(current);
            for (int[] face : FACES) {
                OreWatchRules.Coordinate adjacent = current.offset(face[0], face[1], face[2]);
                BlockInfo info = infoAt(adjacent, cache, blockLookup);
                if (info.air() && !playerBrokenBlocks.contains(adjacent)) {
                    exposedAir = true;
                } else if (info.fluid()) {
                    exposedFluid = true;
                }
            }
            for (OreWatchRules.Offset offset : OreWatchRules.neighbors()) {
                OreWatchRules.Coordinate neighbor = current.offset(offset.x(), offset.y(), offset.z());
                if (!visited.contains(neighbor) && typeAt(neighbor, cache, blockLookup) == ore) {
                    queue.addLast(neighbor);
                }
            }
        }
        return new Result(visited.size(), truncated, exposedAir, exposedFluid);
    }

    private static OreType typeAt(
            OreWatchRules.Coordinate coordinate,
            Map<OreWatchRules.Coordinate, BlockInfo> cache,
            Function<OreWatchRules.Coordinate, BlockInfo> blockLookup) {
        return OreType.fromMaterialName(infoAt(coordinate, cache, blockLookup).materialName());
    }

    private static BlockInfo infoAt(
            OreWatchRules.Coordinate coordinate,
            Map<OreWatchRules.Coordinate, BlockInfo> cache,
            Function<OreWatchRules.Coordinate, BlockInfo> blockLookup) {
        return cache.computeIfAbsent(coordinate, blockLookup);
    }

    public record BlockInfo(String materialName, boolean air, boolean fluid) {}

    public record Result(int size, boolean truncated, boolean exposedAir, boolean exposedFluid) {}
}
