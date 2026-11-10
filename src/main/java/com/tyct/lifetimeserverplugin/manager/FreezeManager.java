package com.tyct.lifetimeserverplugin.manager;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

public class FreezeManager {
    private final Set<UUID> frozenPlayers = new HashSet<>();

    public boolean isFrozen(UUID uuid) {
        return frozenPlayers.contains(uuid);
    }

    public void freezePlayer(UUID uuid) {
        frozenPlayers.add(uuid);
    }

    public void unfreezePlayer(UUID uuid) {
        frozenPlayers.remove(uuid);
    }
}