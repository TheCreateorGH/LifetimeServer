package com.tyct.lifetimeserverplugin.manager;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.tyct.lifetimeserverplugin.manager.ChatArea.ChatArea;
import com.tyct.lifetimeserverplugin.manager.ChatArea.ChatAreaSelector;

class ChatAreaSelectorTest {
    @Test
    void selectsHighestPriorityOverlappingArea() {
        ChatArea low = new ChatArea(
                "low", "Low", "world", 0, 10, 0, 10, 0, 10, 5, true);
        ChatArea high = new ChatArea(
                "high", "High", "world", 5, 15, 5, 15, 5, 15, 20, true);

        ChatArea selected = ChatAreaSelector.select(
                List.of(low, high), "world", 7, 7, 7);

        assertEquals("high", selected.id());
        assertEquals(2, ChatAreaSelector.count(List.of(low, high), "world", 7, 7, 7));
    }
}
