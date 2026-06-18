package com.infiniteplay.temporaldisjunction.mixin;


import com.infiniteplay.temporaldisjunction.*;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.ServerStatsCounter;
import net.minecraft.util.RandomSource;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.attribute.EnvironmentAttributeSystem;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.PhantomSpawner;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.LocalCapture;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Mixin(PhantomSpawner.class)
public class PhantomSpawnerMixin {

    @Shadow
    private int nextTick;

    @Unique
    private static final ThreadLocal<Boolean> SHOULD_SKIP_SPAWN = ThreadLocal.withInitial(() -> false);

    @Unique
    private static final ThreadLocal<ServerLevel> CURRENT_WORLD = new ThreadLocal<>();

    @Unique
    private static final Map<String, Long> PHANTOM_DELAYS = new ConcurrentHashMap<>();

    @Inject(at = @At("HEAD"), method = "tick")
    private void onSpawnStart(ServerLevel world, boolean spawnAnimals, CallbackInfo ci) {
        CURRENT_WORLD.set(world);
        SHOULD_SKIP_SPAWN.set(false);
    }

    @Inject(at = @At("RETURN"), method = "tick")
    private void onSpawnReturn(ServerLevel world, boolean spawnAnimals, CallbackInfo ci) {
        this.nextTick = 0;
        SHOULD_SKIP_SPAWN.remove();
        CURRENT_WORLD.remove();
    }

    @Inject(
            method = "tick",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/stats/ServerStatsCounter;getValue(Lnet/minecraft/stats/Stat;)I", shift = At.Shift.BEFORE),
            locals = LocalCapture.CAPTURE_FAILHARD
    )
    private void beforeTimeSinceRest(
            ServerLevel world,
            boolean spawnAnimals,
            CallbackInfo ci,
            RandomSource random,
            java.util.Iterator<ServerPlayer> iterator,
            ServerPlayer serverPlayerEntity,
            BlockPos blockPos,
            DifficultyInstance localDifficulty,
            ServerStatsCounter serverStatHandler
    ) {
        DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(
                Vec3.atCenterOf(blockPos),
                world.dimension().identifier().toString()
        );

        String tag = "PHANTOM_SPAWNER@" + world.dimension().identifier()
                + "@" + serverPlayerEntity.getStringUUID();
        SharedRegionClock clock = SharedRegionClockManager.getClock(
                region == null ? 1.0f : region.getRawTimeMultiplier(),
                tag
        );

        if ((region != null && temporaldisjunction$calcAmbientDarkness(world, region, blockPos) < 5)
                || (region == null && world.getSkyDarken() < 5)
                || !world.dimensionType().hasSkyLight()) {
            SHOULD_SKIP_SPAWN.set(true);
            return;
        }

        long requiredNanos = PHANTOM_DELAYS.computeIfAbsent(
                tag,
                key -> 60_000_000_000L + ModUtils.nextLong(60_000_000_000L)
        );
        if (!clock.tryConsume(tag, requiredNanos)) {
            SHOULD_SKIP_SPAWN.set(true);
        } else {
            PHANTOM_DELAYS.remove(tag);
            SHOULD_SKIP_SPAWN.set(false);
        }
    }

    @WrapOperation(
            method = "tick",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/EntityType;create(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/EntitySpawnReason;)Lnet/minecraft/world/entity/Entity;")
    )
    private Entity modifyCreateEntity(EntityType<?> instance, Level world, EntitySpawnReason reason, Operation<Entity> original) {
        if (!Boolean.TRUE.equals(SHOULD_SKIP_SPAWN.get())) {
            return original.call(instance, world, reason);
        }
        return null;
    }

    @Unique
    private int temporaldisjunction$calcAmbientDarkness(ServerLevel world, DisjunctionField region, BlockPos pos) {
        EnvironmentAttributeSystem.Builder builder = EnvironmentAttributeSystem.builder().addDefaultLayers(world);
        long regionTime = region.timeOfDay % 24000L;
        world.dimensionType().timelines().forEach(timeline -> builder.addTimelineLayer(timeline, clock -> regionTime));

        Float skyLightFactor = builder.build().getValue(EnvironmentAttributes.SKY_LIGHT_FACTOR, Vec3.atCenterOf(pos));
        double rainFactor = 1.0D - region.getRainGradient(1.0f) * 5.0D / 16.0D;
        double thunderFactor = 1.0D - region.getThunderGradient(1.0f) * 5.0D / 16.0D;
        return (int) ((1.0D - skyLightFactor * rainFactor * thunderFactor) * 11.0D);
    }

}
