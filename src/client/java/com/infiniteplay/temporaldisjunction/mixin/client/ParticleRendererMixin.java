package com.infiniteplay.temporaldisjunction.mixin.client;

import com.infiniteplay.temporaldisjunction.TemporalDisjunctionMod;
import com.infiniteplay.temporaldisjunction.TemporalDisjunctionUnitClient;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleRenderer;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ParticleRenderer.class)
public abstract class ParticleRendererMixin {
    @WrapWithCondition(
            method = "tick",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/particle/ParticleRenderer;tickParticle(Lnet/minecraft/client/particle/Particle;)V")
    )
    private boolean modifyTickParticle(ParticleRenderer<?> instance, Particle particle) {
        Vec3d particlePos = new Vec3d(((IParticle) particle).getX(), ((IParticle) particle).getY(), ((IParticle) particle).getZ());
        return TemporalDisjunctionUnitClient.shouldTickClient(TemporalDisjunctionMod.currentRenderK, particlePos);
    }
}
