package com.infiniteplay.temporaldisjunction.mixin.client;

import com.infiniteplay.temporaldisjunction.TemporalDisjunctionMod;
import com.infiniteplay.temporaldisjunction.TemporalDisjunctionUnitClient;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleGroup;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ParticleGroup.class)
public abstract class ParticleRendererMixin {
    @WrapWithCondition(
            method = "tickParticles",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/particle/ParticleGroup;tickParticle(Lnet/minecraft/client/particle/Particle;)V")
    )
    private boolean modifyTickParticle(ParticleGroup<?> instance, Particle particle) {
        Vec3 particlePos = new Vec3(((IParticle) particle).getX(), ((IParticle) particle).getY(), ((IParticle) particle).getZ());
        return TemporalDisjunctionUnitClient.shouldTickClient(TemporalDisjunctionMod.currentRenderK, particlePos);
    }
}
