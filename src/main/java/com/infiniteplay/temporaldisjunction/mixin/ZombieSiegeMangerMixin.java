package com.infiniteplay.temporaldisjunction.mixin;

import com.infiniteplay.temporaldisjunction.DisjunctionField;
import com.infiniteplay.temporaldisjunction.ServerPlayerEntityAccessor;
import com.infiniteplay.temporaldisjunction.SharedRegionClock;
import com.infiniteplay.temporaldisjunction.SharedRegionClockManager;
import com.infiniteplay.temporaldisjunction.TemporalDisjunctionUnit;
import com.infiniteplay.temporaldisjunction.ZombieSiegeManagerAccessor;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.clock.ClockTimeMarkers;
import net.minecraft.world.clock.ClockTimeMarker;
import net.minecraft.world.clock.ServerClockManager;
import net.minecraft.world.clock.WorldClock;
import net.minecraft.world.entity.ai.village.VillageSiege;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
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

@Mixin(VillageSiege.class)
public class ZombieSiegeMangerMixin implements ZombieSiegeManagerAccessor {


    @Unique
    private @Nullable DisjunctionField currentField = null;

    @Unique
    private final Map<String, VillageSiege> regionManagers = new ConcurrentHashMap<>();

    @Unique
    private static final ThreadLocal<Boolean> IN_CUSTOM_SPAWN = ThreadLocal.withInitial(() -> false);

    @Unique
    private final ThreadLocal<ServerPlayer> serverPlayerEntity = new ThreadLocal<>();

    @WrapOperation(
            method = "tick(Lnet/minecraft/server/level/ServerLevel;Z)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerLevel;isBrightOutside()Z")
    )
    private boolean modifyIsBrightOutside(ServerLevel instance, Operation<Boolean> original) {
        if (currentField != null) {
            return currentField.isDay(instance.dimensionType());
        }
        return original.call(instance);
    }

    @WrapOperation(
            method = "tick(Lnet/minecraft/server/level/ServerLevel;Z)V",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/clock/ServerClockManager;isAtTimeMarker(Lnet/minecraft/core/Holder;Lnet/minecraft/resources/ResourceKey;)Z"
            )
    )
    private boolean modifyIsAtTimeMarker(
            ServerClockManager instance,
            net.minecraft.core.Holder<WorldClock> clock,
            ResourceKey<ClockTimeMarker> marker,
            Operation<Boolean> original
    ) {
        if (currentField != null && marker.equals(ClockTimeMarkers.ROLL_VILLAGE_SIEGE)) {
            long timeOfDay = Math.floorMod(currentField.timeOfDay, 24000L);
            return timeOfDay == 18000L;
        }
        return original.call(instance, clock, marker);
    }

    @WrapOperation(
            method = "tryToSetupSiege",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Player;blockPosition()Lnet/minecraft/core/BlockPos;")
    )
    private BlockPos modifyGetBlockPos(Player instance, Operation<BlockPos> original) {
        if (instance instanceof ServerPlayer player) {
            serverPlayerEntity.set(player);
        }
        return original.call(instance);
    }

    @WrapOperation(
            method = "tryToSetupSiege",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerLevel;isVillage(Lnet/minecraft/core/BlockPos;)Z")
    )
    private boolean modifyIsVillage(ServerLevel instance, BlockPos blockPos, Operation<Boolean> original) {
        ServerPlayer player = serverPlayerEntity.get();
        serverPlayerEntity.remove();
        if (player == null) {
            return original.call(instance, blockPos);
        }

        Vec3 pos = player.position();
        if (currentField != null && !currentField.contains(pos)) {
            return false;
        } else if (currentField == null && ((ServerPlayerEntityAccessor) player).isInsideSomeField()) {
            return false;
        }
        return original.call(instance, blockPos);
    }

    @Inject(
            method = "tick(Lnet/minecraft/server/level/ServerLevel;Z)V",
            at = @At(value = "FIELD", target = "Lnet/minecraft/world/entity/ai/village/VillageSiege;nextSpawnTime:I", opcode = Opcodes.GETFIELD),
            cancellable = true
    )
    private void modifyCountdown(ServerLevel world, boolean spawnMonsters, CallbackInfo ci) {
        if (!TemporalDisjunctionUnit.shouldTick(currentField)) {
            ci.cancel();
        }
    }

    @Inject(method = "tick(Lnet/minecraft/server/level/ServerLevel;Z)V", at = @At("HEAD"), cancellable = true)
    private void onSpawn(ServerLevel world, boolean spawnMonsters, CallbackInfo ci) {
        if (IN_CUSTOM_SPAWN.get()) {
            return;
        }

        IN_CUSTOM_SPAWN.set(true);
        try {
            runForRegion(world, spawnMonsters, null, (VillageSiege) (Object) this);

            Map<String, DisjunctionField> regions = TemporalDisjunctionUnit.dimensionRegionsServerMap
                    .get(world.dimension().identifier().toString());
            if (regions != null) {
                for (DisjunctionField region : regions.values()) {
                    VillageSiege manager = regionManagers.computeIfAbsent(
                            region.id,
                            id -> new VillageSiege()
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
    private void runForRegion(ServerLevel world, boolean spawnMonsters, @Nullable DisjunctionField region, VillageSiege manager) {
        if (region != null && region.isRewind) {
            return;
        }

        float multiplier = region == null ? 1.0f : region.getRawTimeMultiplier();
        String tag = "ZOMBIE_SIEGE@" + world.dimension().identifier()
                + "@" + (region == null ? "GLOBAL" : region.id);
        SharedRegionClock clock = SharedRegionClockManager.getClock(multiplier, tag);
        if (!clock.tryConsume(tag, 50_000_000L)) {
            return;
        }

        ZombieSiegeManagerAccessor accessor = (ZombieSiegeManagerAccessor) manager;
        do {
            accessor.temporaldisjunction$setCurrentField(region);
            try {
                manager.tick(world, spawnMonsters);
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
