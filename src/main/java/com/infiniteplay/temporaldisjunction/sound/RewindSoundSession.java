package com.infiniteplay.temporaldisjunction.sound;

import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;

import java.util.UUID;

public record RewindSoundSession(
        UUID sessionId,
        String providerKey,
        SoundSessionType type,
        ResourceKey<Level> dimension,
        String regionId,
        SoundAnchor anchor,
        Identifier soundEventId,
        SoundSource source,
        float volume,
        float pitch,
        long seed,
        long startRegionTime,
        Long stopRegionTime
) {
    public RewindSoundSession withUpdate(SoundAnchor newAnchor, float newVolume, float newPitch) {
        return new RewindSoundSession(
                sessionId, providerKey, type, dimension, regionId, newAnchor, soundEventId,
                source, newVolume, newPitch, seed, startRegionTime, stopRegionTime
        );
    }

    public RewindSoundSession stopped(long time) {
        return new RewindSoundSession(
                sessionId, providerKey, type, dimension, regionId, anchor, soundEventId,
                source, volume, pitch, seed, startRegionTime, time
        );
    }
}
