package com.tyct.lifetimeserverplugin.audio;

import java.util.List;
import org.bukkit.Location;

interface AudioBridge {
    AudioPlayback open(List<Location> locations, double range);
}
