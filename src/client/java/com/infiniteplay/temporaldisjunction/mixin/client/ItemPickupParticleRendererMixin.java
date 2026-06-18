package com.infiniteplay.temporaldisjunction.mixin.client;

import com.infiniteplay.temporaldisjunction.TemporalDisjunctionMod;
import com.infiniteplay.temporaldisjunction.TemporalDisjunctionUnitClient;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.particle.ItemPickupParticle;
import net.minecraft.client.particle.ItemPickupParticleGroup;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

@Mixin(ItemPickupParticleGroup.class)
public abstract class ItemPickupParticleRendererMixin {
    @ModifyArgs(
            method = "lambda$extractRenderState$0",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/particle/ItemPickupParticleGroup$ParticleInstance;fromParticle(Lnet/minecraft/client/particle/ItemPickupParticle;Lnet/minecraft/client/Camera;F)Lnet/minecraft/client/particle/ItemPickupParticleGroup$ParticleInstance;"
            )
    )
    private static void modifyItemPickupRenderArgs(Args args) {
        ItemPickupParticle particle = (ItemPickupParticle) args.get(0);
        Vec3 pos = new Vec3(((IParticle) particle).getX(), ((IParticle) particle).getY(), ((IParticle) particle).getZ());
        DeltaTracker counter = TemporalDisjunctionUnitClient.getRenderTickCounterOf(pos);
        float tickProgress = counter != null
                ? counter.getGameTimeDeltaPartialTick(false)
                : TemporalDisjunctionMod.baseTickProgress;
        args.set(2, tickProgress);
    }
}
