package com.tyct.lifetimeserverplugin.orewatch;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class OreWatchRulesTest {
    @Test
    void normalizesOreVariantsAndKeepsNetherGoldSeparate() {
        assertEquals(OreType.IRON, OreType.fromMaterialName("DEEPSLATE_IRON_ORE"));
        assertEquals(OreType.GOLD, OreType.fromMaterialName("GOLD_ORE"));
        assertEquals(OreType.NETHER_GOLD, OreType.fromMaterialName("NETHER_GOLD_ORE"));
        assertEquals(OreType.QUARTZ, OreType.fromMaterialName("NETHER_QUARTZ_ORE"));
        assertNull(OreType.fromMaterialName("STONE"));
    }

    @Test
    void floodFillOffsetsIncludeEveryDiagonal() {
        List<OreWatchRules.Offset> neighbors = OreWatchRules.neighbors();

        assertEquals(26, neighbors.size());
        assertTrue(neighbors.contains(new OreWatchRules.Offset(1, 1, 1)));
        assertTrue(neighbors.contains(new OreWatchRules.Offset(-1, 0, 1)));
        assertFalse(neighbors.contains(new OreWatchRules.Offset(0, 0, 0)));
    }

    @Test
    void veinJoiningUsesInclusiveDistanceAndTimeBoundaries() {
        List<OreWatchRules.Coordinate> brokenBlocks = List.of(
                new OreWatchRules.Coordinate(10, 20, 30));

        assertTrue(OreWatchRules.joinsVein(
                16, 20, 30, 13_000, brokenBlocks, 10_000, 3_000, 6.0));
        assertFalse(OreWatchRules.joinsVein(
                17, 20, 30, 13_000, brokenBlocks, 10_000, 3_000, 6.0));
        assertFalse(OreWatchRules.joinsVein(
                16, 20, 30, 13_001, brokenBlocks, 10_000, 3_000, 6.0));
    }

    @Test
    void yawDeltaUsesShortestArc() {
        assertEquals(2.0, OreWatchRules.yawDelta(179.0, -179.0), 0.0001);
        assertEquals(90.0, OreWatchRules.yawDelta(-45.0, 45.0), 0.0001);
    }
}
