package com.infiniteplay.temporaldisjunction.mixin.client;

import com.infiniteplay.temporaldisjunction.TemporalDisjunctionMod;
import com.infiniteplay.temporaldisjunction.TemporalDisjunctionUnitClient;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

@Mixin(EntityRenderDispatcher.class)
public class EntityRenderDispatcherMixin {

    @ModifyArgs(
            method = "extractEntity",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/renderer/entity/EntityRenderer;createRenderState(Lnet/minecraft/world/entity/Entity;F)Lnet/minecraft/client/renderer/entity/state/EntityRenderState;"
            )
    )
    private void modifyTickProgress(Args args) {
        Entity entity = (Entity) args.get(0);
        Vec3 pos = entity.position();
        DeltaTracker counter = TemporalDisjunctionUnitClient.getRenderTickCounterOf(pos);
        float tickProgress = counter != null
                ? counter.getGameTimeDeltaPartialTick(false)
                : TemporalDisjunctionMod.baseTickProgress;
        args.set(1, tickProgress);
    }


}
