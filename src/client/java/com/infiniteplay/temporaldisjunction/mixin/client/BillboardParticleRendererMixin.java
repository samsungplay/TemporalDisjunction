package com.infiniteplay.temporaldisjunction.mixin.client;

import com.infiniteplay.temporaldisjunction.TemporalDisjunctionMod;
import com.infiniteplay.temporaldisjunction.TemporalDisjunctionUnitClient;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.particle.BillboardParticle;
import net.minecraft.client.particle.BillboardParticleRenderer;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

@Mixin(BillboardParticleRenderer.class)
public abstract class BillboardParticleRendererMixin {
    @ModifyArgs(
            method = "render",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/particle/BillboardParticle;render(Lnet/minecraft/client/particle/BillboardParticleSubmittable;Lnet/minecraft/client/render/Camera;F)V"
            )
    )
    private void modifyBillboardRenderArgs(Args args, @Local BillboardParticle particle) {
        Vec3d pos = new Vec3d(((IParticle) particle).getX(), ((IParticle) particle).getY(), ((IParticle) particle).getZ());
        RenderTickCounter counter = TemporalDisjunctionUnitClient.getRenderTickCounterOf(pos);
        float tickProgress = counter != null
                ? counter.getTickProgress(false)
                : TemporalDisjunctionMod.baseTickProgress;
        args.set(2, tickProgress);
    }
}
