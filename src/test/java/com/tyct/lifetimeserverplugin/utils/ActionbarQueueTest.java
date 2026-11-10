package com.tyct.lifetimeserverplugin.utils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;

class ActionbarQueueTest {
    @Test
    void overwriteReplacesOnlySameOrLowerPriority() {
        ActionbarQueue queue = new ActionbarQueue();
        queue.add("low", 10, 100, false);
        queue.add("high", 30, 100, false);
        queue.add("replacement", 10, 100, true);

        assertEquals("high", queue.current(0).message());
        queue.clearAtOrBelow(30);
        assertNull(queue.current(0));
    }

    @Test
    void expiredMessagesAreRemovedBeforeSelection() {
        ActionbarQueue queue = new ActionbarQueue();
        queue.add("expired", 10, 5, false);

        assertNull(queue.current(5));
    }
}
