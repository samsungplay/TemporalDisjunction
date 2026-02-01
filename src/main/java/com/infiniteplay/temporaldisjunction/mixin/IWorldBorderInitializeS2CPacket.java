package com.infiniteplay.temporaldisjunction.mixin;

import net.minecraft.network.packet.s2c.play.WorldBorderInitializeS2CPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(WorldBorderInitializeS2CPacket.class)
public interface IWorldBorderInitializeS2CPacket {
    @Accessor
    double getSize();

    @Accessor
    void setSize(double size);





}
