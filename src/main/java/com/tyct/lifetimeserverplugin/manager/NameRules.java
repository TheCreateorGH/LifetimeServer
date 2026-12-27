package com.tyct.lifetimeserverplugin.manager;

public final class NameRules {
    public static final int MAX_LENGTH = 64;

    private NameRules() {
    }

    public static boolean isValid(String nickname) {
        if (nickname == null) {
            return false;
        }
        String cleaned = nickname.trim();
        return !cleaned.isBlank() && cleaned.length() <= MAX_LENGTH;
    }
}