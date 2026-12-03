package com.tyct.lifetimeserverplugin.orewatch;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class OreVeinScannerTest {
    @Test
    void connectsCornerDiagonalVariantsAsOneVein() {
        Map<OreWatchRules.Coordinate, OreVeinScanner.BlockInfo> blocks = new HashMap<>();
        blocks.put(coordinate(0, 0, 0), block("DIAMOND_ORE"));
        blocks.put(coordinate(1, 1, 1), block("DEEPSLATE_DIAMOND_ORE"));

        OreVeinScanner.Result result = scan(blocks);

        assertEquals(2, result.size());
        assertFalse(result.truncated());
    }

    @Test
    void truncatesOnlyWhenAConnectedBlockExistsBeyondTheLimit() {
        Map<OreWatchRules.Coordinate, OreVeinScanner.BlockInfo> blocks = new HashMap<>();
        for (int x = 0; x <= OreWatchRules.MAX_VEIN_SIZE; x++) {
            blocks.put(coordinate(x, 0, 0), block("DIAMOND_ORE"));
        }

        OreVeinScanner.Result result = scan(blocks);

        assertEquals(OreWatchRules.MAX_VEIN_SIZE, result.size());
        assertTrue(result.truncated());
    }

    @Test
    void excludesPlayerMadeAirFromExposureButKeepsFluidExposure() {
        Map<OreWatchRules.Coordinate, OreVeinScanner.BlockInfo> blocks = Map.of(
                coordinate(0, 0, 0), block("DIAMOND_ORE"),
                coordinate(1, 0, 0), new OreVeinScanner.BlockInfo("AIR", true, false),
                coordinate(0, 1, 0), new OreVeinScanner.BlockInfo("WATER", false, true));

        OreVeinScanner.Result result = OreVeinScanner.scan(
                coordinate(0, 0, 0),
                OreType.DIAMOND,
                Set.of(coordinate(1, 0, 0)),
                location -> blocks.getOrDefault(location, block("STONE")));

        assertFalse(result.exposedAir());
        assertTrue(result.exposedFluid());

        OreVeinScanner.Result naturallyExposed = OreVeinScanner.scan(
                coordinate(0, 0, 0),
                OreType.DIAMOND,
                Set.of(),
                location -> blocks.getOrDefault(location, block("STONE")));
        assertTrue(naturallyExposed.exposedAir());
    }

    @Test
    void exactlySixtyFourConnectedBlocksAreNotMarkedTruncated() {
        Map<OreWatchRules.Coordinate, OreVeinScanner.BlockInfo> blocks = new HashMap<>();
        for (int x = 0; x < OreWatchRules.MAX_VEIN_SIZE; x++) {
            blocks.put(coordinate(x, 0, 0), block("DIAMOND_ORE"));
        }

        OreVeinScanner.Result result = scan(blocks);

        assertEquals(OreWatchRules.MAX_VEIN_SIZE, result.size());
        assertFalse(result.truncated());
    }

    private static OreVeinScanner.Result scan(
            Map<OreWatchRules.Coordinate, OreVeinScanner.BlockInfo> blocks) {
        return OreVeinScanner.scan(
                coordinate(0, 0, 0),
                OreType.DIAMOND,
                Set.of(),
                location -> blocks.getOrDefault(location, block("STONE")));
    }

    private static OreWatchRules.Coordinate coordinate(int x, int y, int z) {
        return new OreWatchRules.Coordinate(x, y, z);
    }

    private static OreVeinScanner.BlockInfo block(String material) {
        return new OreVeinScanner.BlockInfo(material, false, false);
    }
}
