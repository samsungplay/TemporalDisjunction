package com.infiniteplay.temporaldisjunction.mixin;

import com.infiniteplay.temporaldisjunction.BrainActivityContext;
import com.infiniteplay.temporaldisjunction.DisjunctionField;
import com.infiniteplay.temporaldisjunction.TemporalDisjunctionUnit;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.attribute.EnvironmentAttribute;
import net.minecraft.world.attribute.EnvironmentAttributeSystem;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.Brain;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(Brain.class)
public abstract class BrainMixin<E extends LivingEntity> {

    @Redirect(
            method = "updateActivityFromSchedule(Lnet/minecraft/world/attribute/EnvironmentAttributeSystem;JLnet/minecraft/world/phys/Vec3;)V",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/attribute/EnvironmentAttributeSystem;getValue(Lnet/minecraft/world/attribute/EnvironmentAttribute;Lnet/minecraft/world/phys/Vec3;)Ljava/lang/Object;"
            )
    )
    private Object resolveActivityForDisjunction(
            EnvironmentAttributeSystem access,
            EnvironmentAttribute<?> attribute,
            Vec3 pos
    ) {
        LivingEntity entity = BrainActivityContext.get();
        if (entity == null) {
            return access.getValue(attribute, pos);
        }

        DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(
                entity.position(),
                entity.level().dimension().identifier().toString()
        );
        if (region == null) {
            return access.getValue(attribute, pos);
        }

        return buildRegionAttributeAccess(entity.level(), region).getValue(attribute, pos);
    }

    private EnvironmentAttributeSystem buildRegionAttributeAccess(Level level, DisjunctionField region) {
        long regionTime = region.timeOfDay % 24000L;
        if (level instanceof ServerLevel serverLevel) {
            EnvironmentAttributeSystem.Builder builder = EnvironmentAttributeSystem.builder().addDefaultLayers(serverLevel);
            serverLevel.dimensionType().timelines().forEach(timeline -> builder.addTimelineLayer(timeline, clock -> regionTime));
            return builder.build();
        }
        return level.environmentAttributes();
    }


    @Inject(at = @At(value = "HEAD"), method = "startEachNonRunningBehavior")
    private void onStartTasks(ServerLevel world, E entity, CallbackInfo info) {
        BrainActivityContext.set(entity);
    }

    @Inject(at=@At(value="RETURN"), method="tick")
    private void onEndTick(ServerLevel world, E entity, CallbackInfo info) {
        BrainActivityContext.clear();
    }
}
