package com.tyct.lifetimeserverplugin.orewatch;

import java.util.UUID;

public record OreVeinRecord(
        UUID playerUuid,
        String playerName,
        long timestamp,
        String world,
        int x,
        int y,
        int z,
        OreType ore,
        boolean deepslate,
        int count,
        String toolEnchant,
        int minimumDrops,
        int maximumDrops,
        int veinSize,
        boolean veinTruncated,
        boolean exposedAir,
        boolean exposedFluid,
        int sameOreStreak,
        int blocksSinceLastOre,
        Integer timeSinceLastOre,
        boolean lastVeinSameAsThisVein,
        double turnAngle,
        boolean turnedToward,
        double veinScore,
        double suspicionValue
) {}
