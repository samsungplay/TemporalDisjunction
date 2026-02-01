package com.infiniteplay.temporaldisjunction.mixin.client;

import com.infiniteplay.temporaldisjunction.TemporalDisjunctionMod;
import com.infiniteplay.temporaldisjunction.TemporalDisjunctionUnitClient;
import net.minecraft.client.particle.ElderGuardianParticle;
import net.minecraft.client.particle.ElderGuardianParticleRenderer;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

@Mixin(ElderGuardianParticleRenderer.class)
public abstract class ElderGuardianParticleRendererMixin {
    @ModifyArgs(
            method = "method_74275",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/particle/ElderGuardianParticleRenderer$State;create(Lnet/minecraft/client/particle/ElderGuardianParticle;Lnet/minecraft/client/render/Camera;F)Lnet/minecraft/client/particle/ElderGuardianParticleRenderer$State;"
            )
    )
    private static void modifyElderGuardianRenderArgs(Args args) {
        ElderGuardianParticle particle = (ElderGuardianParticle) args.get(0);
        Vec3d pos = new Vec3d(((IParticle) particle).getX(), ((IParticle) particle).getY(), ((IParticle) particle).getZ());
        RenderTickCounter counter = TemporalDisjunctionUnitClient.getRenderTickCounterOf(pos);
        float tickProgress = counter != null
                ? counter.getTickProgress(false)
                : TemporalDisjunctionMod.baseTickProgress;
        args.set(2, tickProgress);
    }
}
