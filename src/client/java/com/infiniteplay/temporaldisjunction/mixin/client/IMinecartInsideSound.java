package com.infiniteplay.temporaldisjunction.mixin.client;


import net.minecraft.client.resources.sounds.RidingMinecartSoundInstance;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(RidingMinecartSoundInstance.class)
public interface IMinecartInsideSound {

    @Accessor
    Player getPlayer();
}
