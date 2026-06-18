package com.infiniteplay.temporaldisjunction.sound;

import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

import java.util.UUID;

public record SoundAnchor(Type type, Vec3 position, BlockPos blockPosition, UUID entityId) {
    public static SoundAnchor position(Vec3 position) {
        return new SoundAnchor(Type.POSITION, position, null, null);
    }

    public static SoundAnchor block(BlockPos position) {
        return new SoundAnchor(Type.BLOCK_POSITION, Vec3.atCenterOf(position), position.immutable(), null);
    }

    public static SoundAnchor entity(UUID entityId, Vec3 lastPosition) {
        return new SoundAnchor(Type.ENTITY_UUID, lastPosition, null, entityId);
    }

    public enum Type {
        POSITION,
        BLOCK_POSITION,
        ENTITY_UUID
    }
}
