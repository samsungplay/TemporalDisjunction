package com.infiniteplay.temporaldisjunction.packets;

import com.infiniteplay.temporaldisjunction.sound.RewindSoundSession;
import com.infiniteplay.temporaldisjunction.sound.SoundAnchor;
import com.infiniteplay.temporaldisjunction.sound.SoundSessionType;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundSource;

import java.util.UUID;

public record RewindSoundSessionStartS2CPacket(
        UUID sessionId,
        SoundSessionType sessionType,
        SoundAnchor anchor,
        Identifier soundEventId,
        SoundSource source,
        float volume,
        float pitch,
        long seed,
        long startRegionTime,
        long currentRegionTime,
        boolean globalTimeline,
        boolean reverse
) implements CustomPacketPayload {
    public static final Type<RewindSoundSessionStartS2CPacket> ID =
            new Type<>(Identifier.parse("temporaldisjunction:sound_session_start"));
    public static final StreamCodec<RegistryFriendlyByteBuf, RewindSoundSessionStartS2CPacket> CODEC =
            StreamCodec.of(
                    (buf, packet) -> {
                        buf.writeUUID(packet.sessionId);
                        buf.writeEnum(packet.sessionType);
                        SoundAnchorCodec.encode(buf, packet.anchor);
                        buf.writeIdentifier(packet.soundEventId);
                        buf.writeEnum(packet.source);
                        buf.writeFloat(packet.volume);
                        buf.writeFloat(packet.pitch);
                        buf.writeLong(packet.seed);
                        buf.writeLong(packet.startRegionTime);
                        buf.writeLong(packet.currentRegionTime);
                        buf.writeBoolean(packet.globalTimeline);
                        buf.writeBoolean(packet.reverse);
                    },
                    buf -> new RewindSoundSessionStartS2CPacket(
                            buf.readUUID(), buf.readEnum(SoundSessionType.class), SoundAnchorCodec.decode(buf),
                            buf.readIdentifier(), buf.readEnum(SoundSource.class), buf.readFloat(), buf.readFloat(),
                            buf.readLong(), buf.readLong(), buf.readLong(), buf.readBoolean(), buf.readBoolean()
                    )
            );

    public static RewindSoundSessionStartS2CPacket of(
            RewindSoundSession session, long currentRegionTime, boolean reverse
    ) {
        return new RewindSoundSessionStartS2CPacket(
                session.sessionId(), session.type(), session.anchor(), session.soundEventId(), session.source(),
                session.volume(), session.pitch(), session.seed(), session.startRegionTime(), currentRegionTime,
                "<global>".equals(session.regionId()), reverse
        );
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return ID;
    }
}
