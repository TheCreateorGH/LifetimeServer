package com.tyct.lifetimeserverplugin.manager;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.tyct.lifetimeserverplugin.manager.ChatArea.ChatHistory;

class ChatHistoryTest {
    @Test
    void retainsOnlyNewestMessagesPerArea() {
        ChatHistory history = new ChatHistory(2);
        history.add("safe", "one");
        history.add("safe", "two");
        history.add("safe", "three");
        history.add("other", "unrelated");

        assertEquals(List.of("two", "three"), history.get("safe"));
        assertEquals(List.of("unrelated"), history.get("other"));
    }

    @Test
    void zeroCapacityDisablesStorage() {
        ChatHistory history = new ChatHistory(0);
        history.add("safe", "message");

        assertTrue(history.get("safe").isEmpty());
    }
}
