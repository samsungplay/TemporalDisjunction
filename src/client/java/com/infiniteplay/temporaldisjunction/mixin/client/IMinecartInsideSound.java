package com.infiniteplay.temporaldisjunction.mixin.client;


import net.minecraft.client.sound.MinecartInsideSoundInstance;
import net.minecraft.entity.player.PlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(MinecartInsideSoundInstance.class)
public interface IMinecartInsideSound {

    @Accessor
    PlayerEntity getPlayer();
}
