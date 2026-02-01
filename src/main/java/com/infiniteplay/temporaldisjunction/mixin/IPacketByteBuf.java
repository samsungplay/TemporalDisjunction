package com.infiniteplay.temporaldisjunction.mixin;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.PacketByteBuf;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(PacketByteBuf.class)
public interface IPacketByteBuf {
    @Accessor
    ByteBuf getParent();
}
