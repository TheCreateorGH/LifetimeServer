package com.tyct.lifetimeserverplugin.manager.ChatArea;

import java.util.Collection;
import java.util.Comparator;


public final class ChatAreaSelector {
    private ChatAreaSelector() {
    }

    public static ChatArea select(
            Collection<ChatArea> areas, String world, int x, int y, int z) {
        return areas.stream()
                .filter(area -> area.contains(world, x, y, z))
                .max(Comparator.comparingInt(ChatArea::priority))
                .orElse(null);
    }

    public static long count(
            Collection<ChatArea> areas, String world, int x, int y, int z) {
        return areas.stream().filter(area -> area.contains(world, x, y, z)).count();
    }
}
