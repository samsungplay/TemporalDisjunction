package com.infiniteplay.temporaldisjunction.mixin;

import com.infiniteplay.temporaldisjunction.*;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.village.ZombieSiegeManager;
import org.jetbrains.annotations.Nullable;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Mixin(ZombieSiegeManager.class)
public class ZombieSiegeMangerMixin implements ZombieSiegeManagerAccessor {

    @Shadow private ZombieSiegeManager.State state;
    @Unique
    private @Nullable DisjunctionField currentField = null;
    @Unique
    private final Map<String, ZombieSiegeManager> regionManagers = new ConcurrentHashMap<>();
    @Unique
    private static final ThreadLocal<Boolean> IN_CUSTOM_SPAWN = ThreadLocal.withInitial(() -> false);


    @WrapOperation(
            method="spawn(Lnet/minecraft/server/world/ServerWorld;Z)V",
            at= @At(value = "INVOKE", target = "Lnet/minecraft/server/world/ServerWorld;isDay()Z")
    )
    private boolean modifyIsDay(ServerWorld instance, Operation<Boolean> original) {
        if (currentField != null) {
            return currentField.isDay(instance.getDimension());
        }
        return original.call(instance);
    }

    @WrapOperation(
            method = "spawn(Lnet/minecraft/server/world/ServerWorld;Z)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/server/world/ServerWorld;getTimeOfDay()J")
    )
    private long modifyGetTimeOfDay(ServerWorld instance, Operation<Long> original) {
        if (currentField != null) {
            return currentField.timeOfDay;
        }
        return original.call(instance);
    }

    @Unique
    ThreadLocal<ServerPlayerEntity> serverPlayerEntity = new ThreadLocal<>();
    @WrapOperation(
            method = "spawn(Lnet/minecraft/server/world/ServerWorld;)Z",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/player/PlayerEntity;getBlockPos()Lnet/minecraft/util/math/BlockPos;")
    )
    private BlockPos modifyGetBlockPos(PlayerEntity instance, Operation<BlockPos> original) {
        serverPlayerEntity.set((ServerPlayerEntity) instance);
        return original.call(instance);
    }

    @WrapOperation(
            method="spawn(Lnet/minecraft/server/world/ServerWorld;)Z",
            at= @At(value = "INVOKE", target = "Lnet/minecraft/server/world/ServerWorld;isNearOccupiedPointOfInterest(Lnet/minecraft/util/math/BlockPos;)Z")
    )
    private boolean modifyIsNearOccupiedPoint(ServerWorld instance, BlockPos blockPos, Operation<Boolean> original) {
        ServerPlayerEntity player = serverPlayerEntity.get();
        serverPlayerEntity.remove();
        Vec3d pos = player.getEntityPos();
        if (currentField != null && !currentField.contains(pos)) {
            return false;
        } else if (currentField == null && ((ServerPlayerEntityAccessor)player).isInsideSomeField()) {
            return false;
        }
        return original.call(instance, blockPos);
    }

    @Inject(
            method = "spawn(Lnet/minecraft/server/world/ServerWorld;Z)V",
            at = @At(value = "FIELD", target = "Lnet/minecraft/village/ZombieSiegeManager;countdown:I", opcode = Opcodes.GETFIELD),
            cancellable = true
    )
    private void modifyCountdown(ServerWorld world, boolean spawnMonsters, CallbackInfo ci) {
        if (!TemporalDisjunctionUnit.shouldTick(currentField)) {
            ci.cancel();
        }
    }

    @Inject(method = "spawn(Lnet/minecraft/server/world/ServerWorld;Z)V", at = @At("HEAD"), cancellable = true)
    private void onSpawn(ServerWorld world, boolean spawnMonsters, CallbackInfo ci) {
        if (IN_CUSTOM_SPAWN.get()) {
            return;
        }

        IN_CUSTOM_SPAWN.set(true);
        try {
            runForRegion(world, spawnMonsters, null, (ZombieSiegeManager) (Object) this);

            Map<String, DisjunctionField> regions = TemporalDisjunctionUnit.dimensionRegionsServerMap
                    .get(world.getRegistryKey().getValue().toString());
            if (regions != null) {
                for (DisjunctionField region : regions.values()) {
                    ZombieSiegeManager manager = regionManagers.computeIfAbsent(
                            region.id,
                            id -> new ZombieSiegeManager()
                    );
                    runForRegion(world, spawnMonsters, region, manager);
                }
            }
        } finally {
            IN_CUSTOM_SPAWN.set(false);
        }
        ci.cancel();
    }

    @Unique
    private void runForRegion(ServerWorld world, boolean spawnMonsters, @Nullable DisjunctionField region, ZombieSiegeManager manager) {
        if (region != null && region.isRewind) {
            return;
        }

        float multiplier = region == null ? 1.0f : region.getRawTimeMultiplier();
        SharedRegionClock clock = SharedRegionClockManager.getClock(multiplier);
        String tag = "ZOMBIE_SIEGE@" + world.getRegistryKey().getValue()
                + "@" + (region == null ? "GLOBAL" : region.id);
        if (!clock.tryConsume(tag, 50_000_000L)) {
            return;
        }

        ZombieSiegeManagerAccessor accessor = (ZombieSiegeManagerAccessor) manager;
        do {
            accessor.temporaldisjunction$setCurrentField(region);
            try {
                manager.spawn(world, spawnMonsters);
            } finally {
                accessor.temporaldisjunction$setCurrentField(null);
            }
        } while (clock.tryConsume(tag, 50_000_000L));
    }

    @Override
    public void temporaldisjunction$setCurrentField(@Nullable DisjunctionField field) {
        this.currentField = field;
    }

    @Override
    public @Nullable DisjunctionField temporaldisjunction$getCurrentField() {
        return currentField;
    }

}
