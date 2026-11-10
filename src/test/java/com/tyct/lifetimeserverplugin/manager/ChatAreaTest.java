package com.tyct.lifetimeserverplugin.manager;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.tyct.lifetimeserverplugin.manager.ChatArea.ChatArea;

class ChatAreaTest {
    private final ChatArea area = new ChatArea(
            "safe",
            "Saferoom",
            "minigames",
            10,
            20,
            -60,
            -50,
            30,
            40,
            10,
            true);

    @Test
    void includesBoundsAndExcludesOtherWorlds() {
        assertTrue(area.contains("minigames", 10, -60, 30));
        assertTrue(area.contains("minigames", 20, -50, 40));
        assertFalse(area.contains("minigames", 21, -50, 40));
        assertFalse(area.contains("world", 10, -60, 30));
    }

    @Test
    void disabledAreaNeverMatches() {
        ChatArea disabled = new ChatArea(
                area.id(), area.display(), area.world(),
                area.minX(), area.maxX(), area.minY(), area.maxY(),
                area.minZ(), area.maxZ(), area.priority(), false);

        assertFalse(disabled.contains("minigames", 10, -60, 30));
    }
}
