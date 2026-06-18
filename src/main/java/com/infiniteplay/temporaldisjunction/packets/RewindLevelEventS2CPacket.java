package com.infiniteplay.temporaldisjunction.packets;

import com.infiniteplay.temporaldisjunction.sound.RewindLevelEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

import java.util.UUID;

public record RewindLevelEventS2CPacket(
        UUID eventId,
        BlockPos position,
        int levelEventId,
        int data,
        boolean global
) implements CustomPacketPayload {
    public static final Type<RewindLevelEventS2CPacket> ID =
            new Type<>(Identifier.parse("temporaldisjunction:rewind_level_event"));

    public static final StreamCodec<RegistryFriendlyByteBuf, RewindLevelEventS2CPacket> CODEC =
            StreamCodec.of(
                    (buf, packet) -> {
                        buf.writeUUID(packet.eventId);
                        buf.writeBlockPos(packet.position);
                        buf.writeInt(packet.levelEventId);
                        buf.writeInt(packet.data);
                        buf.writeBoolean(packet.global);
                    },
                    buf -> new RewindLevelEventS2CPacket(
                            buf.readUUID(),
                            buf.readBlockPos(),
                            buf.readInt(),
                            buf.readInt(),
                            buf.readBoolean()
                    )
            );

    public static RewindLevelEventS2CPacket from(RewindLevelEvent event) {
        return new RewindLevelEventS2CPacket(
                event.eventId(),
                event.position(),
                event.levelEventId(),
                event.data(),
                event.global()
        );
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return ID;
    }
}
