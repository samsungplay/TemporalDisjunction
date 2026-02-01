package com.infiniteplay.temporaldisjunction.mixin;


import com.infiniteplay.temporaldisjunction.*;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.block.BlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityData;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnReason;
import net.minecraft.fluid.FluidState;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.stat.ServerStatHandler;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.LocalDifficulty;
import net.minecraft.world.World;
import net.minecraft.world.spawner.PhantomSpawner;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.LocalCapture;

@Mixin(PhantomSpawner.class)
public class PhantomSpawnerMixin {

    @Shadow
    private int cooldown;

    @Unique
    ThreadLocal<Boolean> spawnedAny = new ThreadLocal<>();
    @Unique
    ThreadLocal<Boolean> shouldSkipSpawn = new ThreadLocal<>();

    @Unique
    private static final ThreadLocal<ServerWorld> CURRENT_WORLD = new ThreadLocal<>();

    @Inject(at = @At(value = "HEAD"), method = "spawn")
    private void onSpawnStart(ServerWorld world, boolean spawnAnimals, CallbackInfo ci) {
        CURRENT_WORLD.set(world);
        spawnedAny.set(false);
    }

    @Inject(at = @At(value = "RETURN"), method = "spawn")
    private void onSpawnReturn(ServerWorld world, boolean spawnAnimals, CallbackInfo ci) {
        this.cooldown = 0;
        shouldSkipSpawn.remove();
        spawnedAny.remove();
        CURRENT_WORLD.remove();
    }

    @Inject(
            method = "spawn",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/stat/ServerStatHandler;getStat(Lnet/minecraft/stat/Stat;)I", shift = At.Shift.BEFORE),
            locals = LocalCapture.CAPTURE_FAILHARD
    )
    private void beforeTimeSinceRest(
            ServerWorld world,
            boolean spawnAnimals,
            CallbackInfo ci,
            Random random,
            java.util.Iterator<ServerPlayerEntity> iterator,
            ServerPlayerEntity serverPlayerEntity,
            BlockPos blockPos,
            LocalDifficulty localDifficulty,
            ServerStatHandler serverStatHandler
    ) {
        DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(
                new Vec3d(blockPos.getX(), blockPos.getY(), blockPos.getZ()),
                world.getRegistryKey().getValue().toString()
        );

        SharedRegionClock clock = SharedRegionClockManager.getClock(region == null ? 1.0f : region.getRawTimeMultiplier());
        if (!clock.tryConsume("PHANTOM_SPAWNER@" + serverPlayerEntity.getUuidAsString(), 60_000_000_000L + ModUtils.nextLong(60_000_000_000L))
                || (region != null && FieldLightingProvider.calcAmbientDarkness(region) < 5) ||
                (region == null && world.getAmbientDarkness() < 5) || !world.getDimension().hasSkyLight()
        ) {
            shouldSkipSpawn.set(true);
        } else {
            shouldSkipSpawn.set(false);
            spawnedAny.set(true);
        }
    }

    @WrapOperation(
            method = "spawn",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/EntityType;create(Lnet/minecraft/world/World;Lnet/minecraft/entity/SpawnReason;)Lnet/minecraft/entity/Entity;")
    )
    private Entity modifyCreateEntity(EntityType instance, World world, SpawnReason reason, Operation<Entity> original) {
        if (!shouldSkipSpawn.get()) {
            return original.call(instance, world, reason);
        }
        return null;
    }


}
