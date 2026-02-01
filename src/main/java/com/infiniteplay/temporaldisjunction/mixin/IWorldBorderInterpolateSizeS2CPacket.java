package com.infiniteplay.temporaldisjunction.mixin;

import net.minecraft.network.packet.s2c.play.WorldBorderInterpolateSizeS2CPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(WorldBorderInterpolateSizeS2CPacket.class)
public interface IWorldBorderInterpolateSizeS2CPacket {

    @Accessor
    double getSize();

    @Accessor
    void setSize(double size)
;


}
