package com.tyct.lifetimeserverplugin.audio;

import de.maxhenkel.voicechat.api.BukkitVoicechatService;
import de.maxhenkel.voicechat.api.VoicechatApi;
import de.maxhenkel.voicechat.api.VoicechatPlugin;
import de.maxhenkel.voicechat.api.VoicechatServerApi;
import de.maxhenkel.voicechat.api.audiochannel.AudioChannel;
import de.maxhenkel.voicechat.api.audiochannel.LocationalAudioChannel;
import de.maxhenkel.voicechat.api.opus.OpusEncoder;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.plugin.RegisteredServiceProvider;

final class VoiceChatAudioBridge implements AudioBridge, VoicechatPlugin {
    private volatile VoicechatServerApi api;

    private VoiceChatAudioBridge() {
    }

    static VoiceChatAudioBridge connect() {
        RegisteredServiceProvider<BukkitVoicechatService> registration =
                Bukkit.getServicesManager().getRegistration(BukkitVoicechatService.class);
        if (registration == null || registration.getProvider() == null) {
            return null;
        }
        VoiceChatAudioBridge bridge = new VoiceChatAudioBridge();
        registration.getProvider().registerPlugin(bridge);
        return bridge;
    }

    boolean isReady() {
        return api != null;
    }

    @Override
    public String getPluginId() {
        return "lifetimeserver_audio";
    }

    @Override
    public void initialize(VoicechatApi api) {
        if (api instanceof VoicechatServerApi serverApi) {
            this.api = serverApi;
        }
    }

    @Override
    public AudioPlayback open(List<Location> locations, double range) {
        List<LocationalAudioChannel> channels = new ArrayList<>();
        for (Location location : locations) {
            if (location.getWorld() == null) {
                continue;
            }
            LocationalAudioChannel channel = api.createLocationalAudioChannel(
                    UUID.randomUUID(),
                    api.fromServerLevel(location.getWorld()),
                    api.createPosition(location.getX() + 0.5, location.getY() + 0.5, location.getZ() + 0.5));
            if (channel != null) {
                channel.setDistance((float) range);
                channels.add(channel);
            }
        }
        return new Playback(channels, api.createEncoder());
    }

    EncodedPlayback openEncoded(List<Location> locations, double range) {
        List<LocationalAudioChannel> channels = new ArrayList<>();
        for (Location location : locations) {
            if (location.getWorld() == null) {
                continue;
            }
            LocationalAudioChannel channel = api.createLocationalAudioChannel(
                    UUID.randomUUID(),
                    api.fromServerLevel(location.getWorld()),
                    api.createPosition(location.getX() + 0.5, location.getY() + 0.5, location.getZ() + 0.5));
            if (channel != null) {
                channel.setDistance((float) range);
                channels.add(channel);
            }
        }
        return new EncodedPlayback(channels);
    }

    static final class EncodedPlayback implements AutoCloseable {
        private final List<LocationalAudioChannel> channels;

        private EncodedPlayback(List<LocationalAudioChannel> channels) {
            this.channels = channels;
        }

        void broadcast(byte[] frame) {
            for (AudioChannel channel : channels) {
                if (!channel.isClosed()) {
                    channel.send(frame);
                }
            }
        }

        @Override
        public void close() {
            for (AudioChannel channel : channels) {
                channel.flush();
            }
        }
    }

    static final class Playback implements AudioPlayback {
        private final List<LocationalAudioChannel> channels;
        private final OpusEncoder encoder;

        private Playback(List<LocationalAudioChannel> channels, OpusEncoder encoder) {
            this.channels = channels;
            this.encoder = encoder;
        }

        public void broadcast(short[] frame) {
            byte[] encoded = encoder.encode(frame);
            for (AudioChannel channel : channels) {
                if (!channel.isClosed()) {
                    channel.send(encoded);
                }
            }
        }

        @Override
        public void close() {
            encoder.close();
            for (AudioChannel channel : channels) {
                channel.flush();
            }
        }
    }
}
