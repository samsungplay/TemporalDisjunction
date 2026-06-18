package com.infiniteplay.temporaldisjunction.packets;

import com.infiniteplay.temporaldisjunction.sound.RewindSoundEvent;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

import java.util.UUID;

public record RewindOneShotSoundS2CPacket(
        UUID eventId,
        Identifier soundEventId,
        long seed,
        Vec3 position,
        SoundSource source,
        float volume,
        float pitch,
        Direction direction,
        long frameOffset
) implements CustomPacketPayload {
    public static final Type<RewindOneShotSoundS2CPacket> ID =
            new Type<>(Identifier.parse("temporaldisjunction:rewind_one_shot_sound"));

    public static final StreamCodec<RegistryFriendlyByteBuf, RewindOneShotSoundS2CPacket> CODEC =
            StreamCodec.of(
                    (buf, packet) -> {
                        buf.writeUUID(packet.eventId);
                        buf.writeIdentifier(packet.soundEventId);
                        buf.writeLong(packet.seed);
                        buf.writeDouble(packet.position.x);
                        buf.writeDouble(packet.position.y);
                        buf.writeDouble(packet.position.z);
                        buf.writeEnum(packet.source);
                        buf.writeFloat(packet.volume);
                        buf.writeFloat(packet.pitch);
                        buf.writeEnum(packet.direction);
                        buf.writeLong(packet.frameOffset);
                    },
                    buf -> new RewindOneShotSoundS2CPacket(
                            buf.readUUID(),
                            buf.readIdentifier(),
                            buf.readLong(),
                            new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble()),
                            buf.readEnum(SoundSource.class),
                            buf.readFloat(),
                            buf.readFloat(),
                            buf.readEnum(Direction.class),
                            buf.readLong()
                    )
            );

    public static RewindOneShotSoundS2CPacket reverse(RewindSoundEvent event) {
        return new RewindOneShotSoundS2CPacket(
                event.eventId(),
                event.soundEventId(),
                event.seed(),
                event.position(),
                event.source(),
                event.volume(),
                event.pitch(),
                Direction.REVERSE,
                0L
        );
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return ID;
    }

    public enum Direction {
        FORWARD,
        REVERSE
    }
}
