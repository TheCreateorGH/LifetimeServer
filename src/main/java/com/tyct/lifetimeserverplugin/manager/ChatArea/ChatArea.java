package com.tyct.lifetimeserverplugin.manager.ChatArea;

import org.bukkit.Location;
import org.bukkit.World;

public record ChatArea(
        String id,
        String display,
        String world,
        int minX,
        int maxX,
        int minY,
        int maxY,
        int minZ,
        int maxZ,
        int priority,
        boolean enabled
) {
    public boolean contains(Location location) {
        World currentWorld = location.getWorld();
        return enabled
                && currentWorld != null
                && currentWorld.getName().equals(world)
                && contains(currentWorld.getName(), location.getBlockX(), location.getBlockY(),
                        location.getBlockZ());
    }

    public boolean contains(String worldName, int x, int y, int z) {
        return enabled
                && world.equals(worldName)
                && x >= minX && x <= maxX
                && y >= minY && y <= maxY
                && z >= minZ && z <= maxZ;
    }
}
