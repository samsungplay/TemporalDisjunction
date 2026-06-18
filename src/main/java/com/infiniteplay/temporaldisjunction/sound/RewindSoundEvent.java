package com.infiniteplay.temporaldisjunction.sound;

import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.UUID;

public record RewindSoundEvent(
        UUID eventId,
        ResourceKey<Level> dimension,
        Vec3 position,
        Identifier soundEventId,
        SoundSource source,
        float volume,
        float pitch,
        long seed,
        long regionTime
) {
}
