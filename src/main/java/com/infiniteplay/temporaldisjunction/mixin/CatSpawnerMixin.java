package com.infiniteplay.temporaldisjunction.mixin;


import com.infiniteplay.temporaldisjunction.DisjunctionField;
import com.infiniteplay.temporaldisjunction.TemporalDisjunctionUnit;
import com.infiniteplay.temporaldisjunction.SharedRegionClock;
import com.infiniteplay.temporaldisjunction.SharedRegionClockManager;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.spawner.CatSpawner;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(CatSpawner.class)
public abstract class CatSpawnerMixin {
    @Shadow
    private int cooldown;


    @Shadow
    protected abstract void spawnInStructure(ServerWorld world, BlockPos pos);

    @Shadow protected abstract void spawnInHouse(ServerWorld world, BlockPos pos);

    @Shadow protected abstract void spawn(BlockPos pos, ServerWorld world, boolean persistent);

    @Inject(at = @At(value = "RETURN"), method = "spawn(Lnet/minecraft/server/world/ServerWorld;Z)V")
    private void onSpawn(ServerWorld world, boolean spawnAnimals, CallbackInfo info) {
        this.cooldown = 0;
    }

    @Inject(at=@At(value="HEAD"), method="spawn(Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/server/world/ServerWorld;Z)V", cancellable = true)
    private void onSpawnGeneral(BlockPos pos, ServerWorld world, boolean persistent, CallbackInfo ci) {
        DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(
                new Vec3d(pos.getX(),pos.getY(),pos.getZ()), world.getRegistryKey().getValue().toString());

        SharedRegionClock clock = SharedRegionClockManager.getClock(region == null ? 1.0f : region.getRawTimeMultiplier());
        String regionTag = "CAT_SPAWNER@" + world.getRegistryKey().getValue()
                + "@" + (region == null ? "GLOBAL" : region.id);
        if(!clock.tryConsume(regionTag, 60_000_000_000L )) {
            ci.cancel();
        }

    }
}
