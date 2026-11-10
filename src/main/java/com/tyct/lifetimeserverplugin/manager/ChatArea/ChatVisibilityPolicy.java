package com.tyct.lifetimeserverplugin.manager.ChatArea;

public final class ChatVisibilityPolicy {
    private ChatVisibilityPolicy() {
    }

    public static boolean canReceiveGlobal(boolean inPrivateArea, boolean globalEnabled) {
        return !inPrivateArea || globalEnabled;
    }

    public static boolean canSendPrivateMessage(String senderArea, String targetArea) {
        return senderArea == null && targetArea == null
                || senderArea != null && senderArea.equals(targetArea);
    }
}
