package com.infiniteplay.temporaldisjunction.mixin.client;

import com.infiniteplay.temporaldisjunction.*;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import net.minecraft.client.particle.*;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ParticleEngine.class)
public abstract class ParticleManagerMixin {

    @WrapWithCondition(
            method = "tick",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/particle/TrackingEmitter;tick()V")
    )
    private boolean modifyEmitterParticleTick(TrackingEmitter emitterParticle) {
        Vec3 particlePos = ((IEmitterParticle) emitterParticle).getEntity().position();
        return TemporalDisjunctionUnitClient.shouldTickClient(TemporalDisjunctionMod.currentRenderK, particlePos);
    }


}
