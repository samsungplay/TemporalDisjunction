package com.infiniteplay.temporaldisjunction.mixin;


import net.minecraft.entity.effect.StatusEffectInstance;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(StatusEffectInstance.class)
public interface IStatusEffectInstance {

    @Accessor
    void setDuration(int duration);

}
