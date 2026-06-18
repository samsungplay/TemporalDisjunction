package com.infiniteplay.temporaldisjunction.packets;

import com.infiniteplay.temporaldisjunction.sound.SoundAnchor;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

import java.util.UUID;

public record RewindSoundSessionSeekS2CPacket(
        UUID sessionId,
        SoundAnchor anchor,
        float volume,
        float pitch,
        long currentRegionTime,
        boolean reverse
) implements CustomPacketPayload {
    public static final Type<RewindSoundSessionSeekS2CPacket> ID =
            new Type<>(Identifier.parse("temporaldisjunction:sound_session_seek"));
    public static final StreamCodec<RegistryFriendlyByteBuf, RewindSoundSessionSeekS2CPacket> CODEC =
            StreamCodec.of(
                    (buf, packet) -> {
                        buf.writeUUID(packet.sessionId);
                        SoundAnchorCodec.encode(buf, packet.anchor);
                        buf.writeFloat(packet.volume);
                        buf.writeFloat(packet.pitch);
                        buf.writeLong(packet.currentRegionTime);
                        buf.writeBoolean(packet.reverse);
                    },
                    buf -> new RewindSoundSessionSeekS2CPacket(
                            buf.readUUID(), SoundAnchorCodec.decode(buf), buf.readFloat(), buf.readFloat(),
                            buf.readLong(), buf.readBoolean()
                    )
            );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return ID;
    }
}
