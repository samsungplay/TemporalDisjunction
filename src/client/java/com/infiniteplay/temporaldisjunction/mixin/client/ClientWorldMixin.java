package com.infiniteplay.temporaldisjunction.mixin.client;


import com.infiniteplay.temporaldisjunction.ModStatusEffects;
import com.infiniteplay.temporaldisjunction.TemporalDisjunctionMod;
import com.infiniteplay.temporaldisjunction.TemporalDisjunctionUnitClient;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import net.minecraft.client.world.ClientChunkManager;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.registry.DynamicRegistryManager;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.EntityList;
import net.minecraft.world.MutableWorldProperties;
import net.minecraft.world.World;
import net.minecraft.world.border.WorldBorder;
import net.minecraft.world.dimension.DimensionType;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

@Mixin(ClientWorld.class)
public abstract class ClientWorldMixin extends World {


    @Shadow
    @Final
    private EntityList entityList;

    protected ClientWorldMixin(MutableWorldProperties properties, RegistryKey<World> registryRef, DynamicRegistryManager registryManager, RegistryEntry<DimensionType> dimensionEntry, boolean isClient, boolean debugWorld, long seed, int maxChainedNeighborUpdates) {
        super(properties, registryRef, registryManager, dimensionEntry, isClient, debugWorld, seed, maxChainedNeighborUpdates);
    }


    @Shadow
    public abstract void tickEntity(Entity entity);


    @Shadow
    @Final
    private ClientWorld.Properties clientWorldProperties;

    @WrapWithCondition(
            method = "tick",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/border/WorldBorder;tick()V")
    )
    private boolean wrapWorldBorderTick(WorldBorder worldBorder) {
        Vec3d pos = new Vec3d(worldBorder.getCenterX(), 0, worldBorder.getCenterZ());
        return TemporalDisjunctionUnitClient.shouldTickClient(TemporalDisjunctionMod.currentRenderK, pos);
    }

    @WrapWithCondition(
            method = "tick",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/world/ClientWorld;tickTime()V")
    )
    private boolean wrapWorldTimeTick(ClientWorld instance) {
        return TemporalDisjunctionMod.currentRenderK < TemporalDisjunctionMod.i;
    }

    @WrapWithCondition(
            method = "tick",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/world/ClientWorld;setLightningTicksLeft(I)V")
    )
    private boolean wrapSetLightningTicksLeft(ClientWorld instance, int lightningTicks) {
        return TemporalDisjunctionMod.currentRenderK < TemporalDisjunctionMod.i;
    }

    @WrapWithCondition(
            method = "tick",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/world/ClientChunkManager;tick(Ljava/util/function/BooleanSupplier;Z)V")
    )
    private boolean wrapClientChunkManagerTick(ClientChunkManager instance, BooleanSupplier shouldKeepTicking, boolean tickChunks) {
        return TemporalDisjunctionMod.currentRenderK < TemporalDisjunctionMod.i;
    }


    @ModifyArgs(
            method = "tickEntities",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/world/EntityList;forEach(Ljava/util/function/Consumer;)V"
            ))
    private void modifyTickEntities(Args args) {
        Consumer<Entity> consumer = (entity) -> {


            if (TemporalDisjunctionUnitClient.getTimeMultiplierClientOf(entity.getEntityPos()) == TemporalDisjunctionMod.DEFAULT_TIME_MULTIPLIER) {
                if (!entity.isRemoved() && !entity.hasVehicle() && TemporalDisjunctionMod.currentRenderK < TemporalDisjunctionMod.i) {
                    this.tickEntity(this::tickEntity, entity);
//                        if(entity.getType() == EntityType.MOOSHROOM) {
//                            System.out.println("Checkpoint #1");
//                        }
                }
            } else {
                if (!entity.isRemoved() && !entity.hasVehicle() && ((TemporalDisjunctionUnitClient.shouldTickClient(TemporalDisjunctionMod.currentRenderK, entity.getEntityPos()) && !TemporalDisjunctionUnitClient.isEntityImmune(entity)) || (TemporalDisjunctionUnitClient.isEntityImmune(entity) && TemporalDisjunctionMod.currentRenderK < TemporalDisjunctionMod.i))) {
                    this.tickEntity(this::tickEntity, entity);

                }
            }


        };
        args.set(0, consumer);
    }


}
