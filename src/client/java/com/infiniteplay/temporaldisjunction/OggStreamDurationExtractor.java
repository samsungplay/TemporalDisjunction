package com.infiniteplay.temporaldisjunction;

import net.minecraft.client.sound.AudioStream;
import net.minecraft.client.sound.OggAudioStream;
import net.minecraft.client.sound.RepeatingAudioStream;
import net.minecraft.util.Identifier;

import java.io.*;

public class OggStreamDurationExtractor {


    private static float getDurationInternal(Identifier id, OggAudioStream stream) {

        try {
            stream.readAll();
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
        long granulepos = stream.field_51457;
        if(granulepos == Long.MAX_VALUE) {
            return -1;
        }
        int sampleRate = stream.info.rate;

        float duration = granulepos / (float) sampleRate;

        TemporalDisjunctionMod.soundDurationMap.put(id.toString(), duration);

        return duration;
    }

    public static float getDuration(Identifier id, AudioStream audioStream) throws Exception {
        if (TemporalDisjunctionMod.soundDurationMap.containsKey(id.toString())) {
            return TemporalDisjunctionMod.soundDurationMap.get(id.toString());
        }
        if (audioStream instanceof OggAudioStream) {
            OggAudioStream stream = (OggAudioStream) audioStream;
            return getDurationInternal(id,stream);
        } else if (audioStream instanceof RepeatingAudioStream) {
            AudioStream delegate = ((RepeatingAudioStream) audioStream).delegate;
            if (delegate instanceof OggAudioStream) {
                return getDurationInternal(id,(OggAudioStream) delegate);
            }
        }

        return -1;
    }


}
