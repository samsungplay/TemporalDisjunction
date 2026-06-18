package com.infiniteplay.temporaldisjunction.packets;

import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;

public interface RawBytePacket {

    byte[] bytes();

    default FriendlyByteBuf asBuf() {
//        TemporalDisjunctionMod.LOGGER.info("asBuf invoked: " + this.getClass().getSimpleName());
        return new FriendlyByteBuf(Unpooled.wrappedBuffer(bytes()));
    }
}
