package com.infiniteplay.temporaldisjunction.packets;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public record TDUBlockEntitySyncS2CPacket(byte[] bytes) implements CustomPacketPayload , RawBytePacket {


    public static final Identifier ID_RAW = Identifier.parse("temporaldisjunction:tdu_block_entity_sync");
    public static final Type<TDUBlockEntitySyncS2CPacket> ID = new Type<>(ID_RAW);
    public static final StreamCodec<RegistryFriendlyByteBuf, TDUBlockEntitySyncS2CPacket> CODEC =
            ByteBufCodecs.BYTE_ARRAY.map(TDUBlockEntitySyncS2CPacket::new, TDUBlockEntitySyncS2CPacket::bytes).cast();

    public TDUBlockEntitySyncS2CPacket(FriendlyByteBuf buf) {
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
