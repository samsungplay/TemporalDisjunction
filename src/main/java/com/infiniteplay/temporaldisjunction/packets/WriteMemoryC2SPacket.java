package com.infiniteplay.temporaldisjunction.packets;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public record WriteMemoryC2SPacket(byte[] bytes) implements CustomPacketPayload, RawBytePacket  {


    public static final Identifier ID_RAW = Identifier.parse("quantum:write_memory");
    public static final Type<WriteMemoryC2SPacket> ID = new Type<>(ID_RAW);
    public static final StreamCodec<RegistryFriendlyByteBuf, WriteMemoryC2SPacket> CODEC =
            ByteBufCodecs.BYTE_ARRAY.map(WriteMemoryC2SPacket::new, WriteMemoryC2SPacket::bytes).cast();

    public WriteMemoryC2SPacket(FriendlyByteBuf buf) {
        this(toByteArray(buf));
    }

    private static byte[] toByteArray(FriendlyByteBuf buf) {
        byte[] arr = new byte[buf.readableBytes()];
        buf.getBytes(0, arr);
        return arr;
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return ID;
    }
}
