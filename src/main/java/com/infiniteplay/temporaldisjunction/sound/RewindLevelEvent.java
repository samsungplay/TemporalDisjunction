package com.infiniteplay.temporaldisjunction.sound;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

import java.util.UUID;

public record RewindLevelEvent(
        UUID eventId,
        ResourceKey<Level> dimension,
        BlockPos position,
        int levelEventId,
        int data,
        boolean global,
        long regionTime
) {
}
