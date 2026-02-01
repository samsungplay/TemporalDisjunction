package com.infiniteplay.temporaldisjunction.mixin;

import com.infiniteplay.temporaldisjunction.TemporalDisjunctionMod;
import com.infiniteplay.temporaldisjunction.SharedRegionClockManager;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import net.minecraft.server.world.*;
import net.minecraft.util.profiler.Profiler;
import net.minecraft.world.SpawnHelper;
import net.minecraft.world.chunk.ChunkManager;
import net.minecraft.world.chunk.WorldChunk;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

import java.util.function.BooleanSupplier;
import java.util.function.Consumer;


@Mixin(ServerChunkManager.class)
public abstract class ServerChunkManagerMixin extends ChunkManager {

    @Shadow
    @Final
    private ServerWorld world;

    @Shadow
    @Final
    private ChunkTicketManager ticketManager;


    @Shadow
    protected abstract void tickChunks();


    @Shadow
    protected abstract void initChunkCaches();


    @Shadow
    protected abstract void ifChunkLoaded(long pos, Consumer<WorldChunk> chunkConsumer);


    @Shadow
    private boolean spawnMonsters;

    @Shadow
    @Nullable
    private SpawnHelper.@Nullable Info spawnInfo;

    @Shadow
    @Final
    public ServerChunkLoadingManager chunkLoadingManager;

    @Shadow
    abstract boolean updateChunks();

    @Shadow
    public abstract void tick(BooleanSupplier shouldKeepTicking, boolean tickChunks);

    @Shadow
    private long lastTickTime;

    @Shadow
    protected abstract void broadcastUpdates(Profiler profiler);

    @Shadow
    protected abstract void tickChunks(Profiler profiler, long timeDelta);



    @WrapWithCondition(
            method = "tick",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/server/world/ChunkTicketManager;tick(Lnet/minecraft/server/world/ServerChunkLoadingManager;)V")
    )
    private boolean modifyTicketManagerTick(ChunkTicketManager instance, ServerChunkLoadingManager serverChunkLoadingManager) {
        //potential critical issue here
        return SharedRegionClockManager.getClock(1.0f).shouldRun() || TemporalDisjunctionMod.isServerClosing;
    }

    @WrapWithCondition(
            method = "tick",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/server/world/ServerChunkManager;updateChunks()Z")
    )
    private boolean modifyUpdateChunks(ServerChunkManager instance) {
        return SharedRegionClockManager.getClock(1.0f).shouldRun() || TemporalDisjunctionMod.isServerClosing;
    }

    @WrapWithCondition(
            method = "tick",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/server/world/ServerChunkLoadingManager;tickEntityMovement()V")
    )
    private boolean modifyTickEntityMovement(ServerChunkLoadingManager instance) {
        return SharedRegionClockManager.getClock(1.0f).shouldRun() || TemporalDisjunctionMod.isServerClosing;
    }

    @WrapWithCondition(
            method = "tick",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/server/world/ServerChunkLoadingManager;tick(Ljava/util/function/BooleanSupplier;)V")
    )
    private boolean modifyChunkLoadingManagerTick(ServerChunkLoadingManager instance, BooleanSupplier shouldKeepTicking) {
        return SharedRegionClockManager.getClock(1.0f).shouldRun() || TemporalDisjunctionMod.isServerClosing;
    }

    @WrapWithCondition(
            method = "tick",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/server/world/ServerChunkManager;initChunkCaches()V")
    )
    private boolean modifyInitChunkCaches(ServerChunkManager instance) {

        return SharedRegionClockManager.getClock(1.0f).shouldRun() || TemporalDisjunctionMod.isServerClosing;
    }


}
