package com.infiniteplay.temporaldisjunction.mixin;


import com.infiniteplay.temporaldisjunction.*;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.registry.tag.BiomeTags;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.Heightmap;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.spawner.PatrolSpawner;
import net.minecraft.world.attribute.EnvironmentAttribute;
import net.minecraft.world.attribute.WorldEnvironmentAttributeAccess;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(PatrolSpawner.class)
public abstract class PatrolSpawnerMixin {

    @Shadow
    private int cooldown;

    @Shadow
    protected abstract boolean spawnPillager(ServerWorld world, BlockPos pos, Random random, boolean captain);

    @Unique
    private static final ThreadLocal<ServerWorld> CURRENT_WORLD = new ThreadLocal<>();

    @Inject(at = @At(value = "HEAD"), method = "spawn", cancellable = true)
    private void onSpawn(ServerWorld world, boolean spawnAnimals, CallbackInfo info) {
        CURRENT_WORLD.set(world);
    }

    @Inject(at = @At(value = "RETURN"), method = "spawn")
    private void onSpawnEnd(ServerWorld world, boolean spawnAnimals, CallbackInfo info) {
        CURRENT_WORLD.remove();
        this.cooldown = 0;
    }

    @ModifyExpressionValue(
            method = "spawn",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/server/world/ServerWorld;isDay()Z")
    )
    private boolean modifyGetDay(boolean original) {
        return true;
    }

    @Redirect(
            method = "spawn",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/attribute/WorldEnvironmentAttributeAccess;getAttributeValue(Lnet/minecraft/world/attribute/EnvironmentAttribute;Lnet/minecraft/util/math/BlockPos;)Ljava/lang/Object;"
            )
    )
    private Object modifyCanPatrolSpawn(
            WorldEnvironmentAttributeAccess access,
            EnvironmentAttribute<?> attribute,
            BlockPos pos
    ) {
        ServerWorld world = CURRENT_WORLD.get();
        if (world == null) {
            return access.getAttributeValue(attribute, pos);
        }

        DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(
                new Vec3d(pos.getX(), pos.getY(), pos.getZ()),
                world.getRegistryKey().getValue().toString()
        );
        if (region == null) {
            return access.getAttributeValue(attribute, pos);
        }

        long regionTime = region.timeOfDay % 24000L;
        return FieldLightingProvider.buildEnvironmentAccess(world, regionTime, region).getAttributeValue(attribute, pos);
    }


    @Inject(at = @At(value = "HEAD"), method = "spawnPillager", cancellable = true)
    private void onSpawnPillager(ServerWorld world, BlockPos pos, Random random, boolean captain, CallbackInfoReturnable<Boolean> cir) {

        DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(new Vec3d(pos.getX(), pos.getY(), pos.getZ()), world.getRegistryKey().getValue().toString());
        SharedRegionClock clock = SharedRegionClockManager.getClock(region == null ? 1.0f : region.getRawTimeMultiplier());
        String regionTag = "PILLAGER_SPAWNER@" + world.getRegistryKey().getValue()
                + "@" + (region == null ? "GLOBAL" : region.id);
        if (captain && !clock.tryConsume(regionTag, 600_000_000_000L + ModUtils.nextLong(60_000_000_000L))) {
            cir.setReturnValue(false);
        } else if (region != null && (!region.isDay(world.getDimension()) || region.timeOfDay / 24000L < 5L)) {
            cir.setReturnValue(false);
        } else if (region == null && (!world.isDay() || world.getTimeOfDay() / 24000L < 5L)) {
            cir.setReturnValue(false);
        }

    }


}
