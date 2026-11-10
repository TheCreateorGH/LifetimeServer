package com.tyct.lifetimeserverplugin.utils;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

final class ActionbarQueue {
    private final List<Entry> entries = new ArrayList<>();
    private long sequence;

    void add(String message, int priority, long expiresAtNanos, boolean overwrite) {
        if (overwrite) {
            entries.removeIf(entry -> entry.priority() <= priority);
        }
        entries.add(new Entry(message, priority, expiresAtNanos, sequence++));
    }

    Entry current(long now) {
        entries.removeIf(entry -> entry.expiresAtNanos() <= now);
        return entries.stream()
                .max(Comparator.comparingInt(Entry::priority)
                        .thenComparingLong(Entry::sequence))
                .orElse(null);
    }

    void clear() {
        entries.clear();
    }

    void clearAtOrBelow(int priority) {
        entries.removeIf(entry -> entry.priority() <= priority);
    }

    boolean isEmpty() {
        return entries.isEmpty();
    }

    record Entry(String message, int priority, long expiresAtNanos, long sequence) {
    }
}
