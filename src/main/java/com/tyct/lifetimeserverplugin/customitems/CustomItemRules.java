package com.tyct.lifetimeserverplugin.customitems;

import org.bukkit.Material;

public final class CustomItemRules {
    private CustomItemRules() {
    }

    public static boolean isHarvestCrop(Material material) {
        return material == Material.WHEAT
                || material == Material.CARROTS
                || material == Material.POTATOES
                || material == Material.BEETROOTS
                || material == Material.NETHER_WART;
    }

    public static boolean isMatureCrop(Material material, int age) {
        if (!isHarvestCrop(material)) {
            return false;
        }
        return material == Material.NETHER_WART ? age == 3 : age == 7;
    }

    public static Material seedFor(Material crop) {
        return switch (crop) {
            case WHEAT -> Material.WHEAT_SEEDS;
            case CARROTS -> Material.CARROT;
            case POTATOES -> Material.POTATO;
            case BEETROOTS -> Material.BEETROOT_SEEDS;
            case NETHER_WART -> Material.NETHER_WART;
            default -> null;
        };
    }

    public static double sniperDamage(double flightDistance, double damagePerBlock) {
        return Math.max(1.0, flightDistance * damagePerBlock);
    }

    public static double playerRemainingHealth(double health, double damage) {
        return Math.max(0.5, health - damage);
    }

    public static int waystoneCost(double distance, boolean crossDimension,
                                   int blocksPerXp, int minimumXp, int maximumXp,
                                   int crossDimensionFee) {
        int cost = (int) Math.ceil(distance / Math.max(1, blocksPerXp));
        cost = Math.max(minimumXp, cost);
        cost = Math.min(maximumXp, cost);
        if (crossDimension) {
            cost += crossDimensionFee;
        }
        return cost;
    }

    public static boolean isAnvil(Material material) {
        return material == Material.ANVIL
                || material == Material.CHIPPED_ANVIL
                || material == Material.DAMAGED_ANVIL;
    }
}
