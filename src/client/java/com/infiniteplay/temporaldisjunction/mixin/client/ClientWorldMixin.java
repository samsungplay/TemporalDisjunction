package com.infiniteplay.temporaldisjunction.mixin.client;


import com.infiniteplay.temporaldisjunction.DisjunctionField;
import com.infiniteplay.temporaldisjunction.TemporalDisjunctionMod;
import com.infiniteplay.temporaldisjunction.TemporalDisjunctionUnitClient;
import com.infiniteplay.temporaldisjunction.mixin.ILivingEntity;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import net.minecraft.client.multiplayer.ClientChunkCache;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.Holder;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.border.WorldBorder;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.storage.WritableLevelData;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

@Mixin(ClientLevel.class)
public abstract class ClientWorldMixin extends Level {


    protected ClientWorldMixin(WritableLevelData properties, ResourceKey<Level> registryRef, RegistryAccess registryManager, Holder<DimensionType> dimensionEntry, boolean isClient, boolean debugWorld, long seed, int maxChainedNeighborUpdates) {
        super(properties, registryRef, registryManager, dimensionEntry, isClient, debugWorld, seed, maxChainedNeighborUpdates);
    }


    @Shadow
    public abstract void tickNonPassenger(Entity entity);

    @Inject(
            method = "levelEvent(Lnet/minecraft/world/entity/Entity;ILnet/minecraft/core/BlockPos;I)V",
            at = @At("HEAD"),
            cancellable = true
    )
    private void temporaldisjunction$suppressVanillaJukebox(
            Entity source,
            int eventId,
            net.minecraft.core.BlockPos position,
            int data,
            CallbackInfo ci
    ) {
        if ((eventId == net.minecraft.world.level.block.LevelEvent.SOUND_PLAY_JUKEBOX_SONG
                || eventId == net.minecraft.world.level.block.LevelEvent.SOUND_STOP_JUKEBOX_SONG)
                && TemporalDisjunctionUnitClient.getDisjunctionFieldOfClient(Vec3.atCenterOf(position)) != null) {
            ci.cancel();
        }
    }

    @WrapWithCondition(
            method = "tick",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/border/WorldBorder;tick()V")
    )
    private boolean wrapWorldBorderTick(WorldBorder worldBorder) {
        Vec3 pos = new Vec3(worldBorder.getCenterX(), 0, worldBorder.getCenterZ());
        return TemporalDisjunctionUnitClient.shouldTickClient(TemporalDisjunctionMod.currentRenderK, pos);
    }

    @WrapWithCondition(
            method = "tick",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/ClientLevel;tickTime()V")
    )
    private boolean wrapWorldTimeTick(ClientLevel instance) {
        return TemporalDisjunctionMod.currentRenderK < TemporalDisjunctionMod.i;
    }

    @WrapWithCondition(
            method = "tick",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/ClientLevel;setSkyFlashTime(I)V")
    )
    private boolean wrapSetLightningTicksLeft(ClientLevel instance, int lightningTicks) {
        return TemporalDisjunctionMod.currentRenderK < TemporalDisjunctionMod.i;
    }

    @WrapWithCondition(
            method = "tick",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/ClientChunkCache;tick(Ljava/util/function/BooleanSupplier;Z)V")
    )
    private boolean wrapClientChunkManagerTick(ClientChunkCache instance, BooleanSupplier shouldKeepTicking, boolean tickChunks) {
        return TemporalDisjunctionMod.currentRenderK < TemporalDisjunctionMod.i;
    }


    @ModifyArgs(
            method = "tickEntities",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/world/level/entity/EntityTickList;forEach(Ljava/util/function/Consumer;)V"
            ))
    private void modifyTickEntities(Args args) {
        Consumer<Entity> consumer = (entity) -> {


            if (TemporalDisjunctionUnitClient.getTimeMultiplierClientOf(entity.position()) == TemporalDisjunctionMod.DEFAULT_TIME_MULTIPLIER) {
                if (!entity.isRemoved() && !entity.isPassenger() && TemporalDisjunctionMod.currentRenderK < TemporalDisjunctionMod.i) {
                    this.guardEntityTick(this::tickNonPassenger, entity);
                }
            } else {
                if (!entity.isRemoved() && !entity.isPassenger() && ((TemporalDisjunctionUnitClient.shouldTickClient(TemporalDisjunctionMod.currentRenderK, entity.position()) && !TemporalDisjunctionUnitClient.isEntityImmune(entity)) || (TemporalDisjunctionUnitClient.isEntityImmune(entity) && TemporalDisjunctionMod.currentRenderK < TemporalDisjunctionMod.i))) {
                    this.guardEntityTick(this::tickNonPassenger, entity);

                }
            }


        };
        args.set(0, consumer);
    }


}
