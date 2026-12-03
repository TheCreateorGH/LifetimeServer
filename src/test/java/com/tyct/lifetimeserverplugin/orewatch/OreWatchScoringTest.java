package com.tyct.lifetimeserverplugin.orewatch;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.EnumMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

class OreWatchScoringTest {
    @Test
    void appliesHiddenTurnRarityAndStreakFactors() {
        Map<OreType, Double> weights = new EnumMap<>(OreType.class);
        weights.put(OreType.DIAMOND, 5.0);
        OreWatchScoring.Settings settings = new OreWatchScoring.Settings(
                weights, 2.0, 3.0, 0.5, 2.0, 100.0, 30.0, 10.0, 20.0);

        OreWatchScoring.Result result = OreWatchScoring.score(
                settings, OreType.DIAMOND, true, true, 0, 3, 0.0, 0, 1_000);

        assertEquals(120.0, result.veinScore(), 0.0001);
        assertEquals(3, result.level());
    }

    @Test
    void decaysPriorScoreBeforeAddingTheNextVein() {
        OreWatchScoring.Settings settings = new OreWatchScoring.Settings(
                Map.of(OreType.COAL, 2.0), 1.0, 1.0, 0.0, 1.0,
                10.0, 30.0, 100.0, 200.0);

        OreWatchScoring.Result result = OreWatchScoring.score(
                settings, OreType.COAL, false, false, 1, 1, 8.0, 1_000, 11_000);

        assertEquals(3.0 + 8.0 / Math.E, result.rollingScore(), 0.0001);
        assertTrue(result.rollingScore() > 0.0);
    }
}
