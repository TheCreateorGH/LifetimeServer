package com.tyct.lifetimeserverplugin.orewatch;

import java.util.ArrayList;
import java.util.List;

public final class OreWatchRules {
    public static final int MAX_VEIN_SIZE = 64;
    private static final List<Offset> NEIGHBORS = createNeighbors();

    private OreWatchRules() {}

    public static List<Offset> neighbors() {
        return NEIGHBORS;
    }

    public static boolean joinsVein(
            int x,
            int y,
            int z,
            long timestamp,
            List<Coordinate> brokenBlocks,
            long lastBreak,
            long maximumGapMillis,
            double maximumDistance) {
        if (timestamp - lastBreak < 0 || timestamp - lastBreak > maximumGapMillis) {
            return false;
        }
        double maximumDistanceSquared = maximumDistance * maximumDistance;
        return brokenBlocks.stream().anyMatch(coordinate -> {
            long dx = (long) x - coordinate.x();
            long dy = (long) y - coordinate.y();
            long dz = (long) z - coordinate.z();
            return dx * dx + dy * dy + dz * dz <= maximumDistanceSquared;
        });
    }

    public static double yawDelta(double previousYaw, double currentYaw) {
        double difference = (currentYaw - previousYaw) % 360.0;
        if (difference > 180.0) {
            difference -= 360.0;
        } else if (difference < -180.0) {
            difference += 360.0;
        }
        return Math.abs(difference);
    }

    private static List<Offset> createNeighbors() {
        List<Offset> offsets = new ArrayList<>(26);
        for (int x = -1; x <= 1; x++) {
            for (int y = -1; y <= 1; y++) {
                for (int z = -1; z <= 1; z++) {
                    if (x != 0 || y != 0 || z != 0) {
                        offsets.add(new Offset(x, y, z));
                    }
                }
            }
        }
        return List.copyOf(offsets);
    }

    public record Offset(int x, int y, int z) {}

    public record Coordinate(int x, int y, int z) {
        public Coordinate offset(int dx, int dy, int dz) {
            return new Coordinate(x + dx, y + dy, z + dz);
        }
    }
}
