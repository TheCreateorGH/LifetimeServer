package com.tyct.lifetimeserverplugin.manager;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.tyct.lifetimeserverplugin.manager.ChatArea.ChatVisibilityPolicy;

class ChatVisibilityPolicyTest {
    @Test
    void privateMessagesOnlyCrossMatchingAreas() {
        assertTrue(ChatVisibilityPolicy.canSendPrivateMessage(null, null));
        assertTrue(ChatVisibilityPolicy.canSendPrivateMessage("safe", "safe"));
        assertFalse(ChatVisibilityPolicy.canSendPrivateMessage("safe", null));
        assertFalse(ChatVisibilityPolicy.canSendPrivateMessage("safe", "other"));
    }

    @Test
    void globalMessagesAreHiddenOnlyForDisabledPrivateAreaViewers() {
        assertTrue(ChatVisibilityPolicy.canReceiveGlobal(false, false));
        assertTrue(ChatVisibilityPolicy.canReceiveGlobal(true, true));
        assertFalse(ChatVisibilityPolicy.canReceiveGlobal(true, false));
    }
}
