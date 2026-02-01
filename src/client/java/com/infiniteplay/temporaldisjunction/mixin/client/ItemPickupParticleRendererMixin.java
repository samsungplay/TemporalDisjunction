package com.infiniteplay.temporaldisjunction.mixin.client;

import com.infiniteplay.temporaldisjunction.TemporalDisjunctionMod;
import com.infiniteplay.temporaldisjunction.TemporalDisjunctionUnitClient;
import net.minecraft.client.particle.ItemPickupParticle;
import net.minecraft.client.particle.ItemPickupParticleRenderer;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

@Mixin(ItemPickupParticleRenderer.class)
public abstract class ItemPickupParticleRendererMixin {
    @ModifyArgs(
            method = "method_74278",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/particle/ItemPickupParticleRenderer$Instance;create(Lnet/minecraft/client/particle/ItemPickupParticle;Lnet/minecraft/client/render/Camera;F)Lnet/minecraft/client/particle/ItemPickupParticleRenderer$Instance;"
            )
    )
    private static void modifyItemPickupRenderArgs(Args args) {
        ItemPickupParticle particle = (ItemPickupParticle) args.get(0);
        Vec3d pos = new Vec3d(((IParticle) particle).getX(), ((IParticle) particle).getY(), ((IParticle) particle).getZ());
        RenderTickCounter counter = TemporalDisjunctionUnitClient.getRenderTickCounterOf(pos);
        float tickProgress = counter != null
                ? counter.getTickProgress(false)
                : TemporalDisjunctionMod.baseTickProgress;
        args.set(2, tickProgress);
    }
}
