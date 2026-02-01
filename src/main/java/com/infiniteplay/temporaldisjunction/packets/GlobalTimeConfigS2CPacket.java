package com.infiniteplay.temporaldisjunction.packets;

import io.netty.buffer.Unpooled;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

public record GlobalTimeConfigS2CPacket(byte[] bytes) implements CustomPayload  {


    public static final Identifier ID_RAW = Identifier.of("quantum", "global_time_config");
    public static final Id<GlobalTimeConfigS2CPacket> ID = new Id<>(ID_RAW);
    public static final PacketCodec<RegistryByteBuf, GlobalTimeConfigS2CPacket> CODEC =
            PacketCodec.tuple(PacketCodecs.BYTE_ARRAY, GlobalTimeConfigS2CPacket::bytes, GlobalTimeConfigS2CPacket::new);

    public GlobalTimeConfigS2CPacket(PacketByteBuf buf) {
        this(toByteArray(buf));
    }

    private static byte[] toByteArray(PacketByteBuf buf) {
        byte[] arr = new byte[buf.readableBytes()];
        buf.getBytes(0, arr);
        return arr;
    }

    public PacketByteBuf asBuf() {
        return new PacketByteBuf(Unpooled.wrappedBuffer(bytes));
    }

    @Override
    public Id<? extends CustomPayload> getId() {
        return ID;
    }
}
