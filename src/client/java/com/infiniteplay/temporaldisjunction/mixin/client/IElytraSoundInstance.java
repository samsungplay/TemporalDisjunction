package com.infiniteplay.temporaldisjunction.mixin.client;


import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.ElytraOnPlayerSoundInstance;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(ElytraOnPlayerSoundInstance.class)
public interface IElytraSoundInstance {

    @Accessor
    LocalPlayer getPlayer();

}
