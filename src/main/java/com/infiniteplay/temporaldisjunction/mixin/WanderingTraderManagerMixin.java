package com.infiniteplay.temporaldisjunction.mixin;

import com.infiniteplay.temporaldisjunction.*;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.entity.passive.WanderingTraderEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.BlockView;
import net.minecraft.world.WanderingTraderManager;
import net.minecraft.world.WorldView;
import net.minecraft.world.level.ServerWorldProperties;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(WanderingTraderManager.class)
public abstract class WanderingTraderManagerMixin {

    @Shadow
    private int spawnTimer;

    @Shadow
    private int spawnDelay;

    @Shadow
    @Final
    private ServerWorldProperties properties;

    @Shadow
    private int spawnChance;

    @Shadow
    @Final
    private Random random;

    @Shadow
    protected abstract void spawnLlama(ServerWorld world, WanderingTraderEntity wanderingTrader, int range);

    @Shadow
    @Nullable
    protected abstract BlockPos getNearbySpawnPos(WorldView world, BlockPos pos, int range);

    @Shadow
    protected abstract boolean doesNotSuffocateAt(BlockView world, BlockPos pos);

    @Shadow
    protected abstract boolean trySpawn(ServerWorld world);

    @Unique
    private int delayElapsed = -1;



    @ModifyExpressionValue(
            method = "<init>",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/ServerWorldProperties;getWanderingTraderSpawnDelay()I")
    )
    private int modifyGetWanderingTraderSpawnDelay(int original) {
        int delayElapsed = 24000 - original;
        if(delayElapsed != 24000) {
            this.delayElapsed = delayElapsed;
        }
        return original;
    }

    @WrapOperation(
            method = "trySpawn",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/WanderingTraderManager;doesNotSuffocateAt(Lnet/minecraft/world/BlockView;Lnet/minecraft/util/math/BlockPos;)Z")
    )
    private boolean modifyDoesNotSuffocateAt(WanderingTraderManager instance, BlockView world, BlockPos blockPos3, Operation<Boolean> original) {
        if(!(world instanceof ServerWorld)) {
            return original.call(instance,world,blockPos3);
        }
        DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(
                new Vec3d(blockPos3.getX(), blockPos3.getY(), blockPos3.getZ()),
                ((ServerWorld) world).getRegistryKey().getValue().toString()
        );
        SharedRegionClock clock = SharedRegionClockManager.getClock(region == null ? 1.0f : region.getRawTimeMultiplier());
        String regionTag = "WANDERING_TRADER_SPAWNER@" + ((ServerWorld) world).getRegistryKey().getValue()
                + "@" + (region == null ? "GLOBAL" : region.id);
        if (delayElapsed != -1) {
            //apply delay already elapsed (as loaded from property)
            clock.customAccumulators.put(regionTag, (double) (TemporalDisjunctionMod.MAX_NANOSECONDS_PER_TICK * delayElapsed));
            delayElapsed = -1;
        }
        if (!clock.tryConsume(regionTag, 1_200_000_000_000L)) {
            this.spawnDelay = lastSpawnDelay;
            this.spawnTimer = lastSpawnTimer;
            return false;
        }
        return original.call(instance,world, blockPos3);
    }


    @Unique
    private int lastSpawnTimer;
    @Unique
    private int lastSpawnDelay;

    @Inject(at=@At(value="HEAD"), method="spawn")
    private void onSpawn(ServerWorld world, boolean spawnMonsters, CallbackInfo ci) {
        this.lastSpawnTimer = this.spawnTimer;
        this.lastSpawnDelay = this.spawnDelay;
    }



}
