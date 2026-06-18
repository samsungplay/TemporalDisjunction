package com.infiniteplay.temporaldisjunction.sound;

import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundSource;

public record DesiredSoundSession(
        String providerKey,
        SoundSessionType type,
        SoundAnchor anchor,
        Identifier soundEventId,
        SoundSource source,
        float volume,
        float pitch,
        long seed
) {
}
