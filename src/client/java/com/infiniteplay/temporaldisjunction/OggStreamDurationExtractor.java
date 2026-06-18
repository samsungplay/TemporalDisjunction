package com.infiniteplay.temporaldisjunction;

import net.minecraft.client.sounds.AudioStream;
import net.minecraft.client.sounds.JOrbisAudioStream;
import net.minecraft.resources.Identifier;

import java.io.*;
import java.nio.ByteBuffer;
import javax.sound.sampled.AudioFormat;

public class OggStreamDurationExtractor {


    private static float getDurationInternal(Identifier id, JOrbisAudioStream stream) {

        ByteBuffer buffer;
        try {
            buffer = stream.readAll();
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
        AudioFormat format = stream.getFormat();
        int frameSize = format.getFrameSize();
        float frameRate = format.getFrameRate();
        if (frameSize <= 0 || frameRate <= 0.0F) {
            return -1;
        }

        float duration = buffer.limit() / (frameSize * frameRate);

        TemporalDisjunctionMod.soundDurationMap.put(id.toString(), duration);

        return duration;
    }

    public static float getDuration(Identifier id, AudioStream audioStream) throws Exception {
        if (TemporalDisjunctionMod.soundDurationMap.containsKey(id.toString())) {
            return TemporalDisjunctionMod.soundDurationMap.get(id.toString());
        }
        if (audioStream instanceof JOrbisAudioStream) {
            JOrbisAudioStream stream = (JOrbisAudioStream) audioStream;
            return getDurationInternal(id,stream);
        }

        return -1;
    }


}
