package com.tyct.lifetimeserverplugin.audio;

interface AudioPlayback extends AutoCloseable {
    void broadcast(short[] frame);

    @Override
    void close();
}
