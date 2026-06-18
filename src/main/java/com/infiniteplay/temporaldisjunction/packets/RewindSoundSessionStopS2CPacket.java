package com.infiniteplay.temporaldisjunction.packets;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

import java.util.UUID;

public record RewindSoundSessionStopS2CPacket(UUID sessionId) implements CustomPacketPayload {
    public static final Type<RewindSoundSessionStopS2CPacket> ID =
            new Type<>(Identifier.parse("temporaldisjunction:sound_session_stop"));
    public static final StreamCodec<RegistryFriendlyByteBuf, RewindSoundSessionStopS2CPacket> CODEC =
            StreamCodec.of(
                    (buf, packet) -> buf.writeUUID(packet.sessionId),
                    buf -> new RewindSoundSessionStopS2CPacket(buf.readUUID())
            );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return ID;
    }
}
