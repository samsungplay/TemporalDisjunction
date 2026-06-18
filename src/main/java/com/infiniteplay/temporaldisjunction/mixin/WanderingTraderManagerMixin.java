package com.infiniteplay.temporaldisjunction.mixin;

import com.infiniteplay.temporaldisjunction.DisjunctionField;
import com.infiniteplay.temporaldisjunction.ModUtils;
import com.infiniteplay.temporaldisjunction.SharedRegionClock;
import com.infiniteplay.temporaldisjunction.SharedRegionClockManager;
import com.infiniteplay.temporaldisjunction.TemporalDisjunctionUnit;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.npc.wanderingtrader.WanderingTraderSpawner;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.saveddata.WanderingTraderData;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Mixin(WanderingTraderSpawner.class)
public abstract class WanderingTraderManagerMixin {

    @Shadow
    private int tickDelay;

    @Shadow
    private WanderingTraderData traderData;

    @Shadow
    @Final
    private RandomSource random;

    @Unique
    private int lastTickDelay;

    @Unique
    private int lastSpawnDelay = -1;

    @Unique
    private int delayElapsed = -1;

    @Unique
    private static final Map<String, Long> WANDERING_TRADER_DELAYS = new ConcurrentHashMap<>();

    @Inject(at = @At("HEAD"), method = "tick")
    private void onSpawn(ServerLevel level, boolean spawnMonsters, CallbackInfo ci) {
        this.lastTickDelay = this.tickDelay;
        if (this.traderData != null) {
            this.lastSpawnDelay = this.traderData.spawnDelay();
        }
    }

    @WrapOperation(
            method = "tick",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/saveddata/WanderingTraderData;setSpawnDelay(I)V", ordinal = 0)
    )
    private void onSetSpawnDelay(WanderingTraderData data, int spawnDelay, Operation<Void> original) {
        if (this.lastSpawnDelay == -1) {
            int previousDelay = data.spawnDelay();
            int elapsed = 24000 - previousDelay;
            if (elapsed != 24000) {
                this.delayElapsed = elapsed;
            }
            this.lastSpawnDelay = previousDelay;
        }
        original.call(data, spawnDelay);
    }

    @WrapOperation(
            method = "spawn",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/npc/wanderingtrader/WanderingTraderSpawner;hasEnoughSpace(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;)Z")
    )
    private boolean modifyDoesNotSuffocateAt(WanderingTraderSpawner instance, BlockGetter level, BlockPos pos, Operation<Boolean> original) {
        if (!(level instanceof ServerLevel serverLevel)) {
            return original.call(instance, level, pos);
        }

        DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(
                Vec3.atCenterOf(pos),
                serverLevel.dimension().identifier().toString()
        );
        String regionTag = "WANDERING_TRADER_SPAWNER@" + serverLevel.dimension().identifier()
                + "@" + (region == null ? "GLOBAL" : region.id);
        float multiplier = region == null ? 1.0f : region.getRawTimeMultiplier();
        SharedRegionClock clock = SharedRegionClockManager.getClock(
                multiplier,
                regionTag
        );
        if (delayElapsed != -1 && multiplier > 0.0f) {
            clock.customAccumulators.putIfAbsent(regionTag, (double) (50_000_000L * delayElapsed));
            delayElapsed = -1;
        }
        long requiredNanos = WANDERING_TRADER_DELAYS.computeIfAbsent(
                regionTag,
                tag -> 1_200_000_000_000L + ModUtils.nextLong(60_000_000_000L)
        );
        if (!clock.tryConsume(regionTag, requiredNanos)) {
            if (this.traderData != null && this.lastSpawnDelay != -1) {
                this.traderData.setSpawnDelay(this.lastSpawnDelay);
            }
            this.tickDelay = this.lastTickDelay;
            return false;
        }
        WANDERING_TRADER_DELAYS.remove(regionTag);
        return original.call(instance, level, pos);
    }
}
