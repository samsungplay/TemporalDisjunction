package com.infiniteplay.temporaldisjunction.mixin.client;


import net.minecraft.client.particle.EmitterParticle;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(EmitterParticle.class)
public interface IEmitterParticle {

    @Accessor
    Entity getEntity()
;
}
