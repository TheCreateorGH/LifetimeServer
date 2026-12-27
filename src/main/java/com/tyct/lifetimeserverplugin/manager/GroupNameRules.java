package com.tyct.lifetimeserverplugin.manager;

public final class GroupNameRules {
    public static final int MAX_LENGTH = 32;

    private GroupNameRules() {
    }

    public static boolean isValid(String name) {
        if (name == null || name.length() > MAX_LENGTH) {
            return false;
        }
        for (char character : name.toCharArray()) {
            boolean valid = (character >= 'a' && character <= 'z')
                    || (character >= 'A' && character <= 'Z')
                    || (character >= '0' && character <= '9')
                    || character == '_' || character == '-';
            if (!valid) {
                return false;
            }
        }
        return !name.isBlank();
    }
}