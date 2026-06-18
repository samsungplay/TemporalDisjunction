package com.infiniteplay.temporaldisjunction.mixin.client;

import net.minecraft.client.resources.sounds.Sound;
import net.minecraft.client.sounds.Weighted;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.List;

@Mixin(net.minecraft.client.sounds.WeighedSoundEvents.class)
public interface IWeighedSoundEvents {
    @Accessor("list")
    List<Weighted<Sound>> temporaldisjunction$getEntries();
}
