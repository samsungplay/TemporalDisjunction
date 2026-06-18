package com.infiniteplay.temporaldisjunction.mixin;


import com.infiniteplay.temporaldisjunction.DisjunctionField;
import com.infiniteplay.temporaldisjunction.TemporalDisjunctionUnit;
import com.infiniteplay.temporaldisjunction.SharedRegionClock;
import com.infiniteplay.temporaldisjunction.SharedRegionClockManager;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.npc.CatSpawner;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(CatSpawner.class)
public abstract class CatSpawnerMixin {
    @Shadow
    private int nextTick;


    @Shadow
    protected abstract void spawnInVillage(ServerLevel world, BlockPos pos);

    @Shadow
    protected abstract void spawnInHut(ServerLevel world, BlockPos pos);

    @Shadow
    protected abstract void spawnCat(BlockPos pos, ServerLevel world, boolean persistent);

    @Inject(at = @At(value = "RETURN"), method = "tick(Lnet/minecraft/server/level/ServerLevel;Z)V")
    private void onSpawn(ServerLevel world, boolean spawnAnimals, CallbackInfo info) {
        this.nextTick = 0;
    }

    @Inject(at = @At(value = "HEAD"), method = "spawnCat(Lnet/minecraft/core/BlockPos;Lnet/minecraft/server/level/ServerLevel;Z)V", cancellable = true)
    private void onSpawnGeneral(BlockPos pos, ServerLevel world, boolean persistent, CallbackInfo ci) {
        String dimension = world.dimension().identifier().toString();
        DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(
                Vec3.atCenterOf(pos), dimension);

        String regionTag = "CAT_SPAWNER@" + dimension
                + "@" + (region == null ? "GLOBAL" : region.id);
        SharedRegionClock clock = SharedRegionClockManager.getClock(
                region == null ? 1.0f : region.getRawTimeMultiplier(),
                regionTag
        );
        if(!clock.tryConsume(regionTag, 60_000_000_000L )) {
            ci.cancel();
        }

    }
}
