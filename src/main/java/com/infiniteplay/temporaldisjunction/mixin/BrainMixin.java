package com.infiniteplay.temporaldisjunction.mixin;

import com.infiniteplay.temporaldisjunction.BrainActivityContext;
import com.infiniteplay.temporaldisjunction.DisjunctionField;
import com.infiniteplay.temporaldisjunction.FieldLightingProvider;
import com.infiniteplay.temporaldisjunction.TemporalDisjunctionUnit;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.ai.brain.Brain;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraft.world.attribute.EnvironmentAttribute;
import net.minecraft.world.attribute.WorldEnvironmentAttributeAccess;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(Brain.class)
public abstract class BrainMixin<E extends LivingEntity> {

    @Redirect(
            method = "refreshActivities(Lnet/minecraft/world/attribute/WorldEnvironmentAttributeAccess;JLnet/minecraft/util/math/Vec3d;)V",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/attribute/WorldEnvironmentAttributeAccess;getAttributeValue(Lnet/minecraft/world/attribute/EnvironmentAttribute;Lnet/minecraft/util/math/Vec3d;)Ljava/lang/Object;"
            )
    )
    private Object resolveActivityForDisjunction(
            WorldEnvironmentAttributeAccess access,
            EnvironmentAttribute<?> attribute,
            Vec3d pos
    ) {
        LivingEntity entity = BrainActivityContext.get();
        if (entity == null) {
            return access.getAttributeValue(attribute, pos);
        }

        DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(
                entity.getEntityPos(),
                entity.getEntityWorld().getRegistryKey().getValue().toString()
        );
        if (region == null) {
            return access.getAttributeValue(attribute, pos);
        }

        return buildRegionAttributeAccess(entity.getEntityWorld(), region).getAttributeValue(attribute, pos);
    }

    private WorldEnvironmentAttributeAccess buildRegionAttributeAccess(World world, DisjunctionField region) {
        long regionTime = region.timeOfDay % 24000L;
        if (world instanceof ServerWorld serverWorld) {
            return FieldLightingProvider.buildEnvironmentAccess(serverWorld, regionTime, region);
        }
        return world.getEnvironmentAttributes();
    }


    @Inject(at = @At(value = "HEAD"), method = "startTasks")
    private void onStartTasks(ServerWorld world, E entity, CallbackInfo info) {
        BrainActivityContext.set(entity);
    }

    @Inject(at=@At(value="RETURN"), method="tick")
    private void onEndTick(ServerWorld world, E entity, CallbackInfo info) {
        BrainActivityContext.clear();
    }
}
