package com.tyct.lifetimeserverplugin.orewatch;

import java.util.EnumMap;
import java.util.Map;

public final class OreWatchScoring {
    private OreWatchScoring() {}

    public static Result score(
            Settings settings,
            OreType ore,
            boolean hidden,
            boolean turnedToward,
            int blocksSinceLastOre,
            int sameOreStreak,
            double previousScore,
            long previousUpdate,
            long now) {
        double rarityFactor = 1.0 + 1.0 / (Math.max(0, blocksSinceLastOre) + 1.0);
        double streakFactor = Math.min(
                settings.maximumStreakFactor(),
                1.0 + Math.max(0, sameOreStreak - 1) * settings.streakFactorPerOre());
        double veinScore = settings.baseWeights().getOrDefault(ore, 1.0)
                * (hidden ? settings.hiddenMultiplier() : 1.0)
                * (turnedToward ? settings.turnMultiplier() : 1.0)
                * rarityFactor
                * streakFactor;
        double elapsedSeconds = Math.max(0.0, (now - previousUpdate) / 1000.0);
        double rollingScore = previousUpdate == 0
                ? veinScore
                : previousScore * Math.exp(-elapsedSeconds / settings.halfLifeSeconds())
                        + veinScore;
        return new Result(veinScore, rollingScore, settings.levelFor(rollingScore));
    }

    public record Result(double veinScore, double rollingScore, int level) {}

    public record Settings(
            Map<OreType, Double> baseWeights,
            double hiddenMultiplier,
            double turnMultiplier,
            double streakFactorPerOre,
            double maximumStreakFactor,
            double halfLifeSeconds,
            double turnThresholdDegrees,
            double levelTwoThreshold,
            double levelThreeThreshold) {

        public Settings {
            EnumMap<OreType, Double> weights = new EnumMap<>(OreType.class);
            weights.putAll(baseWeights);
            if (weights.values().stream().anyMatch(value -> !Double.isFinite(value) || value <= 0.0)) {
                throw new IllegalArgumentException("Ore base scores must be finite and positive.");
            }
            baseWeights = Map.copyOf(weights);
            if (!Double.isFinite(hiddenMultiplier) || hiddenMultiplier <= 0.0
                    || !Double.isFinite(turnMultiplier) || turnMultiplier <= 0.0
                    || !Double.isFinite(streakFactorPerOre) || streakFactorPerOre < 0.0
                    || !Double.isFinite(maximumStreakFactor) || maximumStreakFactor < 1.0
                    || !Double.isFinite(halfLifeSeconds) || halfLifeSeconds <= 0.0
                    || !Double.isFinite(turnThresholdDegrees)
                    || turnThresholdDegrees < 0.0 || turnThresholdDegrees > 180.0
                    || !Double.isFinite(levelTwoThreshold) || levelTwoThreshold <= 0.0
                    || !Double.isFinite(levelThreeThreshold)
                    || levelThreeThreshold < levelTwoThreshold) {
                throw new IllegalArgumentException("Ore Watch scoring configuration is invalid.");
            }
        }

        public static Settings defaults() {
            EnumMap<OreType, Double> weights = new EnumMap<>(OreType.class);
            weights.put(OreType.COAL, 1.0);
            weights.put(OreType.IRON, 1.5);
            weights.put(OreType.COPPER, 1.3);
            weights.put(OreType.GOLD, 2.0);
            weights.put(OreType.NETHER_GOLD, 2.0);
            weights.put(OreType.REDSTONE, 2.0);
            weights.put(OreType.LAPIS, 2.5);
            weights.put(OreType.DIAMOND, 5.0);
            weights.put(OreType.EMERALD, 6.0);
            weights.put(OreType.QUARTZ, 1.5);
            weights.put(OreType.ANCIENT_DEBRIS, 8.0);
            return new Settings(weights, 1.5, 1.25, 0.1, 2.0, 3600.0, 30.0, 10.0, 25.0);
        }

        public int levelFor(double score) {
            if (score >= levelThreeThreshold) {
                return 3;
            }
            if (score >= levelTwoThreshold) {
                return 2;
            }
            return score > 0.0 ? 1 : 0;
        }
    }
}
