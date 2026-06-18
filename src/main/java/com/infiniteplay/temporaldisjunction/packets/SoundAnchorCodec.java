package com.infiniteplay.temporaldisjunction.packets;

import com.infiniteplay.temporaldisjunction.sound.SoundAnchor;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.phys.Vec3;

final class SoundAnchorCodec {
    private SoundAnchorCodec() {
    }

    static void encode(RegistryFriendlyByteBuf buf, SoundAnchor anchor) {
        buf.writeEnum(anchor.type());
        buf.writeDouble(anchor.position().x);
        buf.writeDouble(anchor.position().y);
        buf.writeDouble(anchor.position().z);
        buf.writeBoolean(anchor.blockPosition() != null);
        if (anchor.blockPosition() != null) {
            buf.writeBlockPos(anchor.blockPosition());
        }
        buf.writeBoolean(anchor.entityId() != null);
        if (anchor.entityId() != null) {
            buf.writeUUID(anchor.entityId());
        }
    }

    static SoundAnchor decode(RegistryFriendlyByteBuf buf) {
        SoundAnchor.Type type = buf.readEnum(SoundAnchor.Type.class);
        Vec3 position = new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble());
        var blockPosition = buf.readBoolean() ? buf.readBlockPos() : null;
        var entityId = buf.readBoolean() ? buf.readUUID() : null;
        return new SoundAnchor(type, position, blockPosition, entityId);
    }
}
