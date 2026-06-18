package com.infiniteplay.temporaldisjunction;

import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.client.sounds.WeighedSoundEvents;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;

public final class RewindOneShotSoundInstance extends SimpleSoundInstance implements RewindPlaybackSound {
    private WeighedSoundEvents resolvedEvent;

    public RewindOneShotSoundInstance(
            Identifier identifier,
            SoundSource source,
            float volume,
            float pitch,
            long seed,
            double x,
            double y,
            double z
    ) {
        super(
                identifier, source, volume, pitch, RandomSource.create(seed), false, 0,
                Attenuation.LINEAR, x, y, z, false
        );
    }

    @Override
    public boolean temporaldisjunction$isReverse() {
        return true;
    }

    @Override
    public long temporaldisjunction$frameOffset() {
        return 0L;
    }

    @Override
    public WeighedSoundEvents resolve(SoundManager soundManager) {
        if (resolvedEvent == null) {
            resolvedEvent = super.resolve(soundManager);
        }
        return resolvedEvent;
    }
}
