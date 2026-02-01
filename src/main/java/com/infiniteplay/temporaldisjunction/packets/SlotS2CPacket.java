package com.infiniteplay.temporaldisjunction.packets;

import net.minecraft.network.PacketByteBuf;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

public record SlotS2CPacket(byte[] bytes) implements CustomPayload, RawBytePacket  {


    public static final Identifier ID_RAW = Identifier.of("quantum", "slot");
    public static final Id<SlotS2CPacket> ID = new Id<>(ID_RAW);
    public static final PacketCodec<RegistryByteBuf, SlotS2CPacket> CODEC =
            PacketCodec.tuple(PacketCodecs.BYTE_ARRAY, SlotS2CPacket::bytes, SlotS2CPacket::new);

    public SlotS2CPacket(PacketByteBuf buf) {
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
