package com.tyct.lifetimeserverplugin.audio;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.logging.Level;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.plugin.java.JavaPlugin;

public final class AudioSystemModule {
    private static final int API_INITIALIZATION_ATTEMPTS = 20;

    private final JavaPlugin plugin;
    private final Map<String, AudioSystemModel> systems = new LinkedHashMap<>();
    private final Map<String, BukkitTask> playbackTasks = new ConcurrentHashMap<>();
    private final Map<String, AtomicBoolean> playbackCancelled = new ConcurrentHashMap<>();
    private final Map<String, VoiceChatAudioBridge.EncodedPlayback> customDiscPlaybacks =
            new ConcurrentHashMap<>();
    private Object customDiscHandlerRegistration;
    private final AudioStorageManager storage;
    private final double defaultRange;
    private VoiceChatAudioBridge bridge;
    private BukkitTask initializationTask;
    private boolean enabled;

    public AudioSystemModule(JavaPlugin plugin) {
        this.plugin = plugin;
        this.defaultRange = plugin.getConfig().getDouble("audio-system.default-range", 12.0);
        this.storage = new AudioStorageManager(plugin);
    }

    public void enable() {
        if (!Bukkit.getPluginManager().isPluginEnabled("voicechat")) {
            plugin.getLogger().info("[AudioModule] Simple Voice Chat not found; multi-speaker audio feature disabled.");
            return;
        }
        if (initialize()) {
            return;
        }
        final int[] attempts = {0};
        initializationTask = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            if (initialize() || ++attempts[0] >= API_INITIALIZATION_ATTEMPTS) {
                initializationTask.cancel();
                initializationTask = null;
                if (!enabled) {
                    plugin.getLogger().info(
                            "[AudioModule] Simple Voice Chat API unavailable; audio feature disabled.");
                }
            }
        }, 1L, 10L);
    }

    public boolean isEnabled() {
        return enabled;
    }

    public Collection<AudioSystemModel> systems() {
        return List.copyOf(systems.values());
    }

    public AudioSystemModel find(String id) {
        return systems.get(normalize(id));
    }

    public AudioSystemModel findAtMaster(Location location) {
        return systems.values().stream()
                .filter(model -> AudioSystemModel.sameBlock(model.master(), location))
                .findFirst()
                .orElse(null);
    }

    public AudioSystemModel create(String id, Location master) {
        String normalized = normalize(id);
        if (systems.containsKey(normalized)) {
            return null;
        }
        AudioSystemModel model = new AudioSystemModel(normalized, master, defaultRange, 1.0, false);
        systems.put(normalized, model);
        save();
        return model;
    }

    public boolean remove(String id) {
        AudioSystemModel model = systems.remove(normalize(id));
        if (model == null) {
            return false;
        }
        stop(model);
        save();
        return true;
    }

    public boolean addSpeaker(AudioSystemModel model, Location location) {
        if (speakerOwner(location) != null) {
            return false;
        }
        boolean changed = model.addSpeaker(location);
        if (changed) {
            save();
        }
        return changed;
    }

    public boolean removeSpeaker(AudioSystemModel model, Location location) {
        boolean changed = model.removeSpeaker(location);
        if (changed) {
            save();
        }
        return changed;
    }

    public AudioSystemModel speakerOwner(Location location) {
        return systems.values().stream()
                .filter(model -> model.speakers().stream().anyMatch(speaker -> AudioSystemModel.sameBlock(speaker, location)))
                .findFirst()
                .orElse(null);
    }

    public void save() {
        storage.save(systems);
    }

    public void handleDiscInserted(Location jukebox, org.bukkit.inventory.ItemStack item) {
        if (!enabled) {
            return;
        }
        AudioSystemModel model = systems.values().stream()
                .filter(candidate -> AudioSystemModel.sameBlock(candidate.master(), jukebox))
                .findFirst()
                .orElse(null);
        if (model == null || !model.valid()) {
            return;
        }
        // Custom discs are forwarded through CustomDiscs' packet handler.
        // Normal vanilla discs have no server-side audio stream to relay.
        if (item.getType().name().startsWith("MUSIC_DISC_")) {
            model.active(true);
        }
    }

    public void stopAt(Location location) {
        systems.values().stream()
                .filter(model -> AudioSystemModel.sameBlock(model.master(), location))
                .findFirst()
                .ifPresent(this::stop);
    }

    public void handleBlockBreak(Block block) {
        Location location = block.getLocation();
        AudioSystemModel master = systems.values().stream()
                .filter(model -> AudioSystemModel.sameBlock(model.master(), location))
                .findFirst()
                .orElse(null);
        if (master != null) {
            master.valid(false);
            stop(master);
            save();
            plugin.getLogger().warning("[AudioModule] Master jukebox for system '" + master.id()
                    + "' was destroyed; the system is marked invalid.");
            return;
        }
        for (AudioSystemModel model : systems.values()) {
            if (model.removeSpeaker(location)) {
                save();
            }
        }
    }

    public void handleExplosion(Collection<Block> blocks) {
        blocks.forEach(this::handleBlockBreak);
    }

    public void preview(AudioSystemModel model, Player viewer) {
        if (!enabled) {
            return;
        }
        List<Location> locations = new ArrayList<>();
        locations.add(model.master());
        locations.addAll(model.speakers());
        final int[] ticks = {0};
        final int[] taskIdHolder = {0};
        int taskId = Bukkit.getScheduler().scheduleSyncRepeatingTask(plugin, () -> {
            for (Location location : locations) {
                World world = location.getWorld();
                if (world != null) {
                    world.spawnParticle(Particle.END_ROD, location.clone().add(0.5, 0.6, 0.5),
                            3, 0.15, 0.15, 0.15, 0.01);
                }
            }
            if (++ticks[0] >= 100) {
                Bukkit.getScheduler().cancelTask(taskIdHolder[0]);
            }
        }, 1L, 5L);
        taskIdHolder[0] = taskId;
    }

    public void shutdown() {
        if (initializationTask != null) {
            initializationTask.cancel();
            initializationTask = null;
        }
        unregisterCustomDiscHandler();
        playbackTasks.values().forEach(BukkitTask::cancel);
        playbackTasks.clear();
        customDiscPlaybacks.values().forEach(VoiceChatAudioBridge.EncodedPlayback::close);
        customDiscPlaybacks.clear();
        systems.values().forEach(model -> model.active(false));
        if (enabled) {
            save();
        }
        enabled = false;
    }

    private boolean initialize() {
        if (enabled) {
            return true;
        }
        if (bridge == null) {
            bridge = VoiceChatAudioBridge.connect();
        }
        if (bridge == null || !bridge.isReady()) {
            return false;
        }
        systems.putAll(storage.load(defaultRange));
        enabled = true;
        registerCustomDiscPacketHandler();
        plugin.getLogger().info("[AudioModule] Multi-speaker audio feature enabled.");
        return true;
    }

    private void registerCustomDiscPacketHandler() {
        if (Bukkit.getPluginManager().getPlugin("CustomDiscs") == null) {
            return;
        }
        try {
            Class<?> apiClass = Class.forName("space.subkek.customdiscs.api.CustomDiscsAPI");
            Method getApi = apiClass.getMethod("get");
            Object api = getApi.invoke(null);
            Object manager = apiClass.getMethod("getLavaPlayerManager").invoke(api);
            Class<?> managerClass = manager.getClass().getInterfaces()[0];
            Class<?> packetConsumerClass = Class.forName(
                    "space.subkek.customdiscs.api.LavaPlayerManager$PacketConsumer");
            InvocationHandler handler = (proxy, method, args) -> {
                if ("process".equals(method.getName()) && args != null && args.length == 3) {
                    if (args[0] != null) {
                        customDiscHandlerRegistration = args[0];
                    }
                    Block block = args[1] instanceof Block value ? value : null;
                    byte[] packet = args[2] instanceof byte[] value ? value : null;
                    if (block != null && packet != null) {
                        processCustomDiscPacket(block, packet);
                    }
                    return true;
                }
                return method.getName().equals("equals") ? proxy == args[0] : false;
            };
            Object consumer = Proxy.newProxyInstance(
                    packetConsumerClass.getClassLoader(),
                    new Class<?>[]{packetConsumerClass},
                    handler);
            customDiscHandlerRegistration = managerClass
                    .getMethod("registerPacketHandler",
                            org.bukkit.plugin.Plugin.class,
                            packetConsumerClass)
                    .invoke(manager, plugin, consumer);
            plugin.getLogger().info("[AudioModule] CustomDiscs packet forwarding registered.");
        } catch (ReflectiveOperationException | SecurityException exception) {
            plugin.getLogger().log(Level.WARNING,
                    "[AudioModule] Could not register CustomDiscs packet forwarding.", exception);
        }
    }

    private void unregisterCustomDiscHandler() {
        if (customDiscHandlerRegistration == null) {
            return;
        }
        try {
            customDiscHandlerRegistration.getClass().getInterfaces()[0]
                    .getMethod("unregister")
                    .invoke(customDiscHandlerRegistration);
        } catch (ReflectiveOperationException | SecurityException exception) {
            plugin.getLogger().log(Level.WARNING,
                    "[AudioModule] Could not unregister CustomDiscs packet forwarding.", exception);
        } finally {
            customDiscHandlerRegistration = null;
        }
    }

    private void processCustomDiscPacket(Block block, byte[] packet) {
        AudioSystemModel model = systems.values().stream()
                .filter(candidate -> AudioSystemModel.sameBlock(candidate.master(), block.getLocation()))
                .findFirst()
                .orElse(null);
        if (model == null || !model.valid()) {
            return;
        }
        VoiceChatAudioBridge.EncodedPlayback playback = customDiscPlaybacks.computeIfAbsent(
                model.id(),
                ignored -> {
                    List<Location> speakers = new ArrayList<>(model.speakers());
                    model.active(true);
                    return bridge.openEncoded(speakers, model.range());
                });
        playback.broadcast(packet);
    }

    // private void start(AudioSystemModel model, File track) {
    //     stop(model);
    //     AtomicBoolean cancelled = new AtomicBoolean();
    //     playbackCancelled.put(model.id(), cancelled);
    //     BukkitTask task = Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
    //             AudioPlayback playback = null;
    //         try {
    //             short[] samples = AudioDecoder.decode(track);
    //             List<Location> locations = new ArrayList<>();
    //             locations.add(model.master());
    //             locations.addAll(model.speakers());
    //             playback = bridge.open(locations, model.range());
    //             model.active(true);
    //             for (int offset = 0; offset < samples.length
    //                     && !cancelled.get() && !Thread.currentThread().isInterrupted(); offset += 960) {
    //                 short[] frame = AudioDecoder.frame(samples, offset);
    //                 scale(frame, model.volume());
    //                 playback.broadcast(frame);
    //                 Thread.sleep(20L);
    //             }
    //         } catch (InterruptedException exception) {
    //             Thread.currentThread().interrupt();
    //         } catch (UnsupportedAudioFileException | java.io.IOException exception) {
    //             plugin.getLogger().log(Level.WARNING,
    //                     "[AudioModule] Could not decode track " + track.getName(), exception);
    //         } finally {
    //             if (playback != null) {
    //                 playback.close();
    //             }
    //             model.active(false);
    //             playbackTasks.remove(model.id());
    //             playbackCancelled.remove(model.id());
    //         }
    //     });
    //     playbackTasks.put(model.id(), task);
    // }

    private void stop(AudioSystemModel model) {
        BukkitTask task = playbackTasks.remove(model.id());
        if (task != null) {
            task.cancel();
        }
        AtomicBoolean cancelled = playbackCancelled.remove(model.id());
        if (cancelled != null) {
            cancelled.set(true);
        }
        VoiceChatAudioBridge.EncodedPlayback customDiscPlayback =
                customDiscPlaybacks.remove(model.id());
        if (customDiscPlayback != null) {
            customDiscPlayback.close();
        }
        model.active(false);
    }

    // private File resolveTrack(String referencedFile) {
    //     org.bukkit.plugin.Plugin customDiscs = Bukkit.getPluginManager().getPlugin("CustomDiscs");
    //     File root = customDiscs == null
    //             ? new File(plugin.getDataFolder().getParentFile(), "CustomDiscs/musicdata")
    //             : new File(customDiscs.getDataFolder(), "musicdata");
    //     File track = new File(root, referencedFile);
    //     try {
    //         if (!track.getCanonicalPath().startsWith(root.getCanonicalPath() + File.separator)
    //                 || !track.isFile()) {
    //             return null;
    //         }
    //         return track;
    //     } catch (java.io.IOException exception) {
    //         return null;
    //     }
    // }

    // private void scale(short[] frame, double volume) {
    //     for (int index = 0; index < frame.length; index++) {
    //         frame[index] = (short) Math.max(Short.MIN_VALUE,
    //                 Math.min(Short.MAX_VALUE, Math.round(frame[index] * volume)));
    //     }
    // }

    private String normalize(String id) {
        return Objects.requireNonNull(id, "id").toLowerCase(Locale.ROOT);
    }
}
