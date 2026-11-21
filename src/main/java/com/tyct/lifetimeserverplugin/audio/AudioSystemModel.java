package com.tyct.lifetimeserverplugin.audio;

import java.util.LinkedHashSet;
import java.util.Set;
import org.bukkit.Location;

public final class AudioSystemModel {
    private final String id;
    private Location master;
    private final Set<Location> speakers = new LinkedHashSet<>();
    private double range;
    private double volume;
    private boolean muteJukebox;
    private volatile boolean active;
    private boolean valid = true;

    public AudioSystemModel(String id, Location master, double range, double volume, boolean muteJukebox) {
        this.id = id;
        this.master = master.clone();
        this.range = range;
        this.volume = volume;
        this.muteJukebox = muteJukebox;
    }

    public String id() {
        return id;
    }

    public Location master() {
        return master.clone();
    }

    public void master(Location master) {
        this.master = master.clone();
    }

    public Set<Location> speakers() {
        Set<Location> copy = new LinkedHashSet<>();
        speakers.forEach(location -> copy.add(location.clone()));
        return copy;
    }

    public boolean addSpeaker(Location location) {
        return speakers.add(location.clone());
    }

    public boolean removeSpeaker(Location location) {
        return speakers.removeIf(existing -> sameBlock(existing, location));
    }

    public double range() {
        return range;
    }

    public void range(double range) {
        this.range = range;
    }

    public double volume() {
        return volume;
    }

    public void volume(double volume) {
        this.volume = volume;
    }

    public boolean muteJukebox() {
        return muteJukebox;
    }

    public void muteJukebox(boolean muteJukebox) {
        this.muteJukebox = muteJukebox;
    }

    public boolean active() {
        return active;
    }

    public void active(boolean active) {
        this.active = active;
    }

    public boolean valid() {
        return valid;
    }

    public void valid(boolean valid) {
        this.valid = valid;
    }

    public static boolean sameBlock(Location left, Location right) {
        return left.getWorld() != null
                && right.getWorld() != null
                && left.getWorld().getUID().equals(right.getWorld().getUID())
                && left.getBlockX() == right.getBlockX()
                && left.getBlockY() == right.getBlockY()
                && left.getBlockZ() == right.getBlockZ();
    }

    public static String worldId(Location location) {
        return location.getWorld() == null ? "" : location.getWorld().getUID().toString();
    }
}
