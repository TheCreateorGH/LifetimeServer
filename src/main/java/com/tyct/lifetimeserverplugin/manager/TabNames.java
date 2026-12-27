package com.tyct.lifetimeserverplugin.manager;

public final class TabNames {
    private TabNames() {
    }

    public static String format(String group, String colorCode, String displayName) {
        String name = displayName == null ? "" : displayName;
        if (group == null || group.isBlank()) {
            return colorCode + name;
        }
        return "&d[" + group + "] " + colorCode + name;
    }
}