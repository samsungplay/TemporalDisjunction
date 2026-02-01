package com.infiniteplay.temporaldisjunction.mixin.client;


import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.sound.ElytraSoundInstance;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(ElytraSoundInstance.class)
public interface IElytraSoundInstance {

    @Accessor
    ClientPlayerEntity getPlayer();

}
