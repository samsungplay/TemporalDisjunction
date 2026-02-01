package com.infiniteplay.temporaldisjunction.packets;

import io.netty.buffer.Unpooled;
import net.minecraft.network.PacketByteBuf;

public interface RawBytePacket {

    byte[] bytes();

    default PacketByteBuf asBuf() {
//        TemporalDisjunctionMod.LOGGER.info("asBuf invoked: " + this.getClass().getSimpleName());
        return new PacketByteBuf(Unpooled.wrappedBuffer(bytes()));
    }
}
