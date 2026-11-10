package com.tyct.lifetimeserverplugin.manager.ChatArea;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class ChatHistory {
    private final Map<String, Deque<String>> entries = new HashMap<>();
    private final int maximumSize;

    public ChatHistory(int maximumSize) {
        this.maximumSize = Math.max(0, maximumSize);
    }

    public synchronized void add(String areaId, String message) {
        if (maximumSize == 0) {
            return;
        }
        Deque<String> areaHistory = entries.computeIfAbsent(areaId, ignored -> new ArrayDeque<>());
        areaHistory.addLast(message);
        while (areaHistory.size() > maximumSize) {
            areaHistory.removeFirst();
        }
    }

    public synchronized List<String> get(String areaId) {
        return new ArrayList<>(entries.getOrDefault(areaId, new ArrayDeque<>()));
    }

    public synchronized void clear() {
        entries.clear();
    }

    public synchronized void clear(String areaId) {
        entries.remove(areaId);
    }
}
