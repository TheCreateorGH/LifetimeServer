package com.tyct.lifetimeserverplugin.manager;

public class ServerLockManager {
    private boolean locked = false;

    public boolean isLocked() {
        return locked;
    }

    public void setLocked(boolean locked) {
        this.locked = locked;
    }

    public void toggleLock() {
        this.locked = !this.locked;
    }
}