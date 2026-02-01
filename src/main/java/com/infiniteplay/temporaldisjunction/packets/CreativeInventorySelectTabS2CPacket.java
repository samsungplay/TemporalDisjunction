package com.infiniteplay.temporaldisjunction.packets;

import net.minecraft.network.PacketByteBuf;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

public record CreativeInventorySelectTabS2CPacket(byte[] bytes) implements CustomPayload, RawBytePacket  {


    public static final Identifier ID_RAW = Identifier.of("quantum", "creative_inventory_select_tab");
    public static final Id<CreativeInventorySelectTabS2CPacket> ID = new Id<>(ID_RAW);
    public static final PacketCodec<RegistryByteBuf, CreativeInventorySelectTabS2CPacket> CODEC =
            PacketCodec.tuple(PacketCodecs.BYTE_ARRAY, CreativeInventorySelectTabS2CPacket::bytes, CreativeInventorySelectTabS2CPacket::new);

    public CreativeInventorySelectTabS2CPacket(PacketByteBuf buf) {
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
