package com.infiniteplay.temporaldisjunction;

import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.UUID;

public record RewindParticleEvent(
        UUID eventId,
        ResourceKey<Level> dimension,
        Vec3 position,
        ParticleOptions particle,
        boolean force,
        boolean alwaysShow,
        int count,
        double offsetX,
        double offsetY,
        double offsetZ,
        double maxSpeed,
        UUID targetPlayer,
        Kind kind,
        long regionTime
) {
    public enum Kind {
        BROADCAST,
        TARGETED,
        EXPLOSION
    }
}
