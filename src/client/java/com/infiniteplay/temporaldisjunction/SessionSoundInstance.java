package com.infiniteplay.temporaldisjunction;

import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.client.sounds.WeighedSoundEvents;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;

import java.util.UUID;

public final class SessionSoundInstance extends SimpleSoundInstance implements RewindPlaybackSound {
    private final UUID sessionId;
    private final boolean reverse;
    private final long frameOffset;
    private WeighedSoundEvents resolvedEvent;

    public SessionSoundInstance(
            UUID sessionId,
            Identifier soundEventId,
            SoundSource source,
            float volume,
            float pitch,
            long seed,
            double x,
            double y,
            double z,
            boolean reverse,
            long frameOffset
    ) {
        super(
                soundEventId, source, volume, pitch, RandomSource.create(seed), true, 0,
                Attenuation.LINEAR, x, y, z, false
        );
        this.sessionId = sessionId;
        this.reverse = reverse;
        this.frameOffset = frameOffset;
    }

    public UUID sessionId() {
        return sessionId;
    }

    public boolean reverse() {
        return reverse;
    }

    public long frameOffset() {
        return frameOffset;
    }

    @Override
    public boolean temporaldisjunction$isReverse() {
        return reverse;
    }

    @Override
    public long temporaldisjunction$frameOffset() {
        return frameOffset;
    }

    public void updatePosition(double x, double y, double z) {
        this.x = x;
        this.y = y;
        this.z = z;
    }

    public void updateVolumeAndPitch(float volume, float pitch) {
        this.volume = volume;
        this.pitch = pitch;
    }

    @Override
    public WeighedSoundEvents resolve(SoundManager soundManager) {
        if (resolvedEvent == null) {
            resolvedEvent = super.resolve(soundManager);
        }
        return resolvedEvent;
    }
}
