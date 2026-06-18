package com.infiniteplay.temporaldisjunction.mixin;


import com.infiniteplay.temporaldisjunction.*;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.world.attribute.EnvironmentAttribute;
import net.minecraft.world.attribute.EnvironmentAttributeSystem;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.PatrolSpawner;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Mixin(PatrolSpawner.class)
public abstract class PatrolSpawnerMixin {

    @Shadow
    private int nextTick;

    @Unique
    private static final ThreadLocal<ServerLevel> CURRENT_WORLD = new ThreadLocal<>();

    @Unique
    private static final Map<String, Long> PATROL_DELAYS = new ConcurrentHashMap<>();

    @Inject(at = @At("HEAD"), method = "tick")
    private void onSpawn(ServerLevel world, boolean spawnAnimals, CallbackInfo info) {
        CURRENT_WORLD.set(world);
    }

    @Inject(at = @At("RETURN"), method = "tick")
    private void onSpawnEnd(ServerLevel world, boolean spawnAnimals, CallbackInfo info) {
        CURRENT_WORLD.remove();
        this.nextTick = 0;
    }

    @ModifyExpressionValue(
            method = "tick",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerLevel;isBrightOutside()Z")
    )
    private boolean modifyGetDay(boolean original) {
        return true;
    }

    @Redirect(
            method = "tick",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/attribute/EnvironmentAttributeSystem;getValue(Lnet/minecraft/world/attribute/EnvironmentAttribute;Lnet/minecraft/core/BlockPos;)Ljava/lang/Object;"
            )
    )
    private Object modifyCanPatrolSpawn(
            EnvironmentAttributeSystem access,
            EnvironmentAttribute<?> attribute,
            BlockPos pos
    ) {
        ServerLevel world = CURRENT_WORLD.get();
        if (world == null) {
            return access.getValue(attribute, pos);
        }

        DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(
                Vec3.atCenterOf(pos),
                world.dimension().identifier().toString()
        );
        if (region == null) {
            return access.getValue(attribute, pos);
        }

        long regionTime = region.timeOfDay % 24000L;
        EnvironmentAttributeSystem.Builder builder = EnvironmentAttributeSystem.builder().addDefaultLayers(world);
        world.dimensionType().timelines().forEach(timeline -> builder.addTimelineLayer(timeline, clock -> regionTime));
        return builder.build().getValue(attribute, pos);
    }


    @Inject(at = @At("HEAD"), method = "spawnPatrolMember", cancellable = true)
    private void onSpawnPillager(ServerLevel world, BlockPos pos, RandomSource random, boolean captain, CallbackInfoReturnable<Boolean> cir) {

        String dimension = world.dimension().identifier().toString();
        DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(
                Vec3.atCenterOf(pos),
                dimension
        );
        String regionTag = "PILLAGER_SPAWNER@" + dimension
                + "@" + (region == null ? "GLOBAL" : region.id);
        SharedRegionClock clock = SharedRegionClockManager.getClock(
                region == null ? 1.0f : region.getRawTimeMultiplier(),
                regionTag
        );
        if (region != null && (!region.isDay(world.dimensionType()) || region.timeOfDay / 24000L < 5L)) {
            cir.setReturnValue(false);
            return;
        } else if (region == null && (!world.isBrightOutside() || world.getOverworldClockTime() / 24000L < 5L)) {
            cir.setReturnValue(false);
            return;
        }

        if (captain) {
            long requiredNanos = PATROL_DELAYS.computeIfAbsent(
                    regionTag,
                    tag -> 600_000_000_000L + ModUtils.nextLong(60_000_000_000L)
            );
            if (!clock.tryConsume(regionTag, requiredNanos)) {
                cir.setReturnValue(false);
                return;
            }
            PATROL_DELAYS.remove(regionTag);
        }

    }


}
