package com.infiniteplay.temporaldisjunction.mixin.client;

import com.infiniteplay.temporaldisjunction.*;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.ChannelAccess;
import net.minecraft.client.sounds.SoundEngine;
import net.minecraft.core.BlockPos;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.entity.TickingBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.dimension.DimensionType;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Mixin(Level.class)
public abstract class WorldMixinClient implements LevelAccessor, AutoCloseable {


    @Shadow
    private boolean tickingBlockEntities;

    @Shadow
    @Final
    private List<TickingBlockEntity> pendingBlockEntityTickers;

    @Shadow
    @Final
    protected List<TickingBlockEntity> blockEntityTickers;

    @Shadow
    @Nullable
    public abstract MinecraftServer getServer();

    @Shadow
    @Final
    private boolean isClientSide;

    @Shadow
    public abstract boolean isRaining();



    @Shadow
    public abstract boolean setBlock(BlockPos pos, BlockState state, int flags, int maxUpdateDepth);

    @Shadow
    public @Nullable
    abstract BlockEntity getBlockEntity(BlockPos pos);


    @Shadow
    public abstract ResourceKey<Level> dimension();

    @Shadow
    public abstract RegistryAccess registryAccess();


    @Shadow
    public abstract DimensionType dimensionType();


    @Override
    public void levelEvent(int eventId, BlockPos pos, int data) {
        if (eventId == 1011) {
            Minecraft minecraft = Minecraft.getInstance();
            SoundEngine soundSystem = ((ISoundManager) minecraft.getSoundManager()).getSoundSystem();
            Map<SoundInstance, ChannelAccess.ChannelHandle> sources = ((ISoundSystem) soundSystem).getSources();
            List<SoundInstance> sourceSet = new ArrayList<>(sources.keySet());

            for (int i = 0; i < sourceSet.size(); i++) {
                SoundInstance soundInstance = sourceSet.get(i);
                BlockPos pos1 = new BlockPos((int) Math.floor(soundInstance.getX()), (int) Math.floor(soundInstance.getY()), (int) Math.floor(soundInstance.getZ()));
                if (pos1.equals(pos)) {
                    minecraft.getSoundManager().stop(soundInstance);
                }
            }
        }
        LevelAccessor.super.levelEvent(eventId, pos, data);
    }


    @Inject(at = @At(value = "HEAD"), method = "setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;II)Z")
    private void onSetBlockState(BlockPos pos, BlockState state, int flags, int maxUpdateDepth, CallbackInfoReturnable<Boolean> cir) {
        Level world = (Level) (Object) this;
        if (world.getBlockState(pos).is(Blocks.JUKEBOX) && !state.is(Blocks.JUKEBOX)) {
            Minecraft minecraft = Minecraft.getInstance();
            SoundEngine soundSystem = ((ISoundManager) minecraft.getSoundManager()).getSoundSystem();

            Map<SoundInstance, ChannelAccess.ChannelHandle> sources = ((ISoundSystem) soundSystem).getSources();
            List<SoundInstance> sourceSet = new ArrayList<>(sources.keySet());


            for (int i = 0; i < sourceSet.size(); i++) {
                SoundInstance soundInstance = sourceSet.get(i);

                BlockPos pos1 = new BlockPos((int) Math.floor(soundInstance.getX()), (int) Math.floor(soundInstance.getY()), (int) Math.floor(soundInstance.getZ()));

                if (pos1.equals(pos) && !soundInstance.getIdentifier().equals(BuiltInRegistries.SOUND_EVENT.getKey(SoundEvents.WOOD_BREAK))) {
                    minecraft.getSoundManager().stop(soundInstance);
                }
            }
        }
    }


    @WrapWithCondition(
            method = "tickBlockEntities",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/entity/TickingBlockEntity;tick()V")
    )
    private boolean modifyBlockEntityInvokerTick(TickingBlockEntity instance) {
        BlockEntity blockEntity = this.getBlockEntity(instance.getPos());
        if (blockEntity == null) {
            return true;
        }

        if (!temporaldisjunction$shouldRegionTimeClientTick(blockEntity)) {
            return true;
        }

        return TemporalDisjunctionUnitClient.shouldTickClient(
                TemporalDisjunctionMod.currentRenderK,
                instance.getPos()
        );
    }

    @Unique
    private boolean temporaldisjunction$shouldRegionTimeClientTick(BlockEntity blockEntity) {
        BlockEntityType<?> type = blockEntity.getType();

        return type == BlockEntityType.CHEST
                || type == BlockEntityType.TRAPPED_CHEST
                || type == BlockEntityType.ENDER_CHEST
                || type == BlockEntityType.SHULKER_BOX
                || type == BlockEntityType.BELL;
    }
}
