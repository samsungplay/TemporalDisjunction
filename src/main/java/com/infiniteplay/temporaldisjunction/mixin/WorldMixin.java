package com.infiniteplay.temporaldisjunction.mixin;

import com.infiniteplay.temporaldisjunction.DisjunctionField;
import com.infiniteplay.temporaldisjunction.MemoryBundle;
import com.infiniteplay.temporaldisjunction.RewindEngine;
import com.infiniteplay.temporaldisjunction.TemporalDisjunctionUnit;
import com.infiniteplay.temporaldisjunction.sound.ServerAuxiliarySoundTimeline;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.entity.TickingBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.redstone.Orientation;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Level.class)
public abstract class WorldMixin implements LevelAccessor, AutoCloseable {

    @Shadow
    public abstract @Nullable MinecraftServer getServer();

    @Shadow
    public abstract boolean setBlock(BlockPos pos, BlockState state, int flags, int maxUpdateDepth);

    @Shadow
    public abstract @Nullable BlockEntity getBlockEntity(BlockPos pos);

    @Shadow
    public abstract boolean shouldTickBlocksAt(BlockPos pos);

    @Shadow
    public abstract boolean isClientSide();

    @Inject(method = "createFireworks(DDDDDDLjava/util/List;)V", at = @At("HEAD"))
    private void temporaldisjunction$captureFireworkAudio(
            double x,
            double y,
            double z,
            double velocityX,
            double velocityY,
            double velocityZ,
            java.util.List<net.minecraft.world.item.component.FireworkExplosion> explosions,
            CallbackInfo ci
    ) {
        if ((Object) this instanceof net.minecraft.server.level.ServerLevel level) {
            ServerAuxiliarySoundTimeline.captureFireworks(
                    level, x, y, z, velocityX, velocityY, velocityZ, explosions
            );
        }
    }

    @Inject(at = @At("HEAD"), method = "updateNeighborsAt", cancellable = true)
    private void temporaldisjunction$suppressNeighborUpdatesDuringRewind(BlockPos pos, Block block, Orientation orientation, CallbackInfo info) {
        if (temporaldisjunction$isInRewindRegion(pos)) {
            info.cancel();
        }
    }

    @Inject(at = @At("HEAD"), method = "updateNeighborsAtExceptFromFacing", cancellable = true)
    private void temporaldisjunction$suppressNeighborUpdatesDuringRewind(BlockPos pos, Block block, Direction direction, Orientation orientation, CallbackInfo info) {
        if (temporaldisjunction$isInRewindRegion(pos)) {
            info.cancel();
        }
    }

    @Inject(at = @At("HEAD"), method = "updateNeighbourForOutputSignal", cancellable = true)
    private void temporaldisjunction$suppressOutputSignalUpdatesDuringRewind(BlockPos pos, Block block, CallbackInfo info) {
        if (temporaldisjunction$isInRewindRegion(pos)) {
            info.cancel();
        }
    }

    @Inject(at = @At("HEAD"), method = "neighborChanged(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/Block;Lnet/minecraft/world/level/redstone/Orientation;)V", cancellable = true)
    private void temporaldisjunction$suppressNeighborChangedDuringRewind(BlockPos pos, Block block, Orientation orientation, CallbackInfo info) {
        if (temporaldisjunction$isInRewindRegion(pos)) {
            info.cancel();
        }
    }

    @Inject(at = @At("HEAD"), method = "neighborChanged(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/Block;Lnet/minecraft/world/level/redstone/Orientation;Z)V", cancellable = true)
    private void temporaldisjunction$suppressNeighborChangedDuringRewind(BlockState state, BlockPos pos, Block block, Orientation orientation, boolean notify, CallbackInfo info) {
        if (temporaldisjunction$isInRewindRegion(pos)) {
            info.cancel();
        }
    }

    @Inject(at = @At("HEAD"), method = "neighborShapeChanged", cancellable = true)
    private void temporaldisjunction$suppressNeighborShapeChangedDuringRewind(Direction direction, BlockPos pos, BlockPos neighborPos, BlockState neighborState, int flags, int maxUpdateDepth, CallbackInfo info) {
        if (temporaldisjunction$isInRewindRegion(pos)) {
            info.cancel();
        }
    }

    @Unique
    private boolean temporaldisjunction$isInRewindRegion(BlockPos pos) {
        Level level = (Level) (Object) this;
        if (level.isClientSide()) {
            return false;
        }

        DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(
                Vec3.atLowerCornerOf(pos),
                level.dimension().identifier().toString()
        );
        return region != null && region.isRewind;
    }

    @Inject(
            method = "setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;II)Z",
            at = @At("HEAD")
    )
    private void onSetBlockState(BlockPos pos, BlockState state, int flags, int maxUpdateDepth, CallbackInfoReturnable<Boolean> cir) {
        Level level = (Level) (Object) this;
        if (level.isClientSide()) {
            return;
        }

        String dimension = level.dimension().identifier().toString();
        Vec3 eventPos = Vec3.atLowerCornerOf(pos);
        DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(eventPos, dimension);
        if (region != null && region.isRewind) {
            return;
        }

        BlockEntity blockEntity = level.getBlockEntity(pos);
        if (blockEntity != null) {
            CompoundTag nbt = blockEntity.saveWithFullMetadata(level.registryAccess());
            MemoryBundle memory = new MemoryBundle(
                    MemoryBundle.MemoryType.BLOCK_ENTITY_UPDATE,
                    level.dimension(),
                    pos,
                    nbt
            );
            RewindEngine.remember(dimension, region == null ? level.getGameTime() : region.time, memory);
        }

        BlockState oldState = level.getBlockState(pos);
        if (!oldState.equals(state)) {
            // Rewind is newest-first, so record NBT before the state change. The
            // block will then be recreated before its block-entity data is loaded.
            MemoryBundle memory = new MemoryBundle(
                    MemoryBundle.MemoryType.BLOCK_UPDATE,
                    pos,
                    oldState,
                    level.dimension()
            );
            RewindEngine.remember(dimension, region == null ? level.getGameTime() : region.time, memory);
        }
    }

    @Inject(method = "isRainingAt", at = @At("HEAD"), cancellable = true)
    private void onIsRainingAt(BlockPos pos, CallbackInfoReturnable<Boolean> info) {
        Level level = (Level) (Object) this;
        String dimension = level.dimension().identifier().toString();
        DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(Vec3.atLowerCornerOf(pos), dimension);
        if (region == null) {
            return;
        }

        if (!region.isRaining(level.dimensionType())) {
            info.setReturnValue(false);
            return;
        }

        if (!level.canSeeSky(pos)) {
            info.setReturnValue(false);
            return;
        }

        if (level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, pos).getY() > pos.getY()) {
            info.setReturnValue(false);
            return;
        }

        Biome biome = level.getBiome(pos).value();
        info.setReturnValue(biome.getPrecipitationAt(pos, level.getSeaLevel()) == Biome.Precipitation.RAIN);
    }

    @WrapWithCondition(
            method = "tickBlockEntities",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/entity/TickingBlockEntity;tick()V")
    )
    private boolean modifyBlockEntityInvokerTick(TickingBlockEntity instance) {
        Level level = (Level) (Object) this;
        if (!level.isClientSide()) {
            BlockEntity blockEntity = level.getBlockEntity(instance.getPos());
            DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(
                    Vec3.atLowerCornerOf(instance.getPos()),
                    level.dimension().identifier().toString()
            );
//            if (blockEntity != null && blockEntity.getType() == BlockEntityType.PISTON) {
//                return region == null || !region.isRewind;
//            }
            return TemporalDisjunctionUnit.shouldTick(region);
        }
        return true;
    }
}
