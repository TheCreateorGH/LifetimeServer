package com.tyct.lifetimeserverplugin.audio;

import java.io.File;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.UnsupportedAudioFileException;

final class AudioDecoder {
    private static final AudioFormat TARGET = new AudioFormat(48_000f, 16, 1, true, false);

    private AudioDecoder() {
    }

    static short[] decode(File file) throws IOException, UnsupportedAudioFileException {
        try (AudioInputStream source = AudioSystem.getAudioInputStream(file);
                AudioInputStream converted = AudioSystem.getAudioInputStream(TARGET, source)) {
            byte[] bytes = converted.readAllBytes();
            short[] samples = new short[bytes.length / 2];
            ByteBuffer buffer = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN);
            for (int index = 0; index < samples.length; index++) {
                samples[index] = buffer.getShort();
            }
            return samples;
        }
    }

    static short[] frame(short[] samples, int offset) {
        short[] frame = new short[960];
        int length = Math.min(frame.length, samples.length - offset);
        if (length > 0) {
            System.arraycopy(samples, offset, frame, 0, length);
        }
        return frame;
    }
}
