package com.tyct.lifetimeserverplugin.orewatch;

import java.util.Map;

public enum OreType {
    COAL(1, 1),
    IRON(1, 1),
    COPPER(2, 5),
    GOLD(1, 1),
    NETHER_GOLD(2, 6),
    REDSTONE(4, 5),
    LAPIS(4, 9),
    DIAMOND(1, 1),
    EMERALD(1, 1),
    QUARTZ(1, 1),
    ANCIENT_DEBRIS(1, 1);

    private static final Map<String, OreType> MATERIALS = Map.ofEntries(
            Map.entry("COAL_ORE", COAL),
            Map.entry("DEEPSLATE_COAL_ORE", COAL),
            Map.entry("IRON_ORE", IRON),
            Map.entry("DEEPSLATE_IRON_ORE", IRON),
            Map.entry("COPPER_ORE", COPPER),
            Map.entry("DEEPSLATE_COPPER_ORE", COPPER),
            Map.entry("GOLD_ORE", GOLD),
            Map.entry("DEEPSLATE_GOLD_ORE", GOLD),
            Map.entry("NETHER_GOLD_ORE", NETHER_GOLD),
            Map.entry("REDSTONE_ORE", REDSTONE),
            Map.entry("DEEPSLATE_REDSTONE_ORE", REDSTONE),
            Map.entry("LAPIS_ORE", LAPIS),
            Map.entry("DEEPSLATE_LAPIS_ORE", LAPIS),
            Map.entry("DIAMOND_ORE", DIAMOND),
            Map.entry("DEEPSLATE_DIAMOND_ORE", DIAMOND),
            Map.entry("EMERALD_ORE", EMERALD),
            Map.entry("DEEPSLATE_EMERALD_ORE", EMERALD),
            Map.entry("NETHER_QUARTZ_ORE", QUARTZ),
            Map.entry("ANCIENT_DEBRIS", ANCIENT_DEBRIS));

    private final int minimumDrops;
    private final int maximumDrops;

    OreType(int minimumDrops, int maximumDrops) {
        this.minimumDrops = minimumDrops;
        this.maximumDrops = maximumDrops;
    }

    public static OreType fromMaterialName(String materialName) {
        return MATERIALS.get(materialName);
    }

    public static boolean isDeepslateName(String materialName) {
        return materialName.startsWith("DEEPSLATE_");
    }

    public int minimumDropsPerBlock() {
        return minimumDrops;
    }

    public int maximumDropsPerBlock() {
        return maximumDrops;
    }

    public boolean supportsFortune() {
        return this != ANCIENT_DEBRIS;
    }
}
