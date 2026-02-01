package com.infiniteplay.temporaldisjunction.packets;

import net.minecraft.network.PacketByteBuf;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

public record SoundS2CPacket(byte[] bytes) implements CustomPayload , RawBytePacket {


    public static final Identifier ID_RAW = Identifier.of("quantum", "sound");
    public static final Id<SoundS2CPacket> ID = new Id<>(ID_RAW);
    public static final PacketCodec<RegistryByteBuf, SoundS2CPacket> CODEC =
            PacketCodec.tuple(PacketCodecs.BYTE_ARRAY, SoundS2CPacket::bytes, SoundS2CPacket::new);

    public SoundS2CPacket(PacketByteBuf buf) {
        this(toByteArray(buf));
    }

    private static byte[] toByteArray(PacketByteBuf buf) {
        byte[] arr = new byte[buf.readableBytes()];
        buf.getBytes(0, arr);
        return arr;
    }


    @Override
    public Id<? extends CustomPayload> getId() {
        return ID;
    }
}
