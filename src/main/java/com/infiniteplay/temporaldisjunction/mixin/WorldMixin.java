package com.infiniteplay.temporaldisjunction.mixin;

import com.infiniteplay.temporaldisjunction.*;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.inventory.Inventory;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.DynamicRegistryManager;
import net.minecraft.registry.Registries;
import net.minecraft.registry.RegistryKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.Heightmap;
import net.minecraft.world.World;
import net.minecraft.world.WorldAccess;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.chunk.BlockEntityTickInvoker;
import net.minecraft.world.dimension.DimensionType;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Mixin(World.class)
public abstract class WorldMixin implements WorldAccess, AutoCloseable {


    @Shadow
    private boolean iteratingTickingBlockEntities;

    @Shadow
    @Final
    private List<BlockEntityTickInvoker> pendingBlockEntityTickers;

    @Shadow
    @Final
    protected List<BlockEntityTickInvoker> blockEntityTickers;

    @Shadow
    @Nullable
    public abstract MinecraftServer getServer();

    @Shadow
    @Final
    public boolean isClient;

    @Shadow
    public abstract boolean isRaining();



    @Shadow
    public abstract boolean setBlockState(BlockPos pos, BlockState state, int flags, int maxUpdateDepth);

    @Shadow
    public @Nullable
    abstract BlockEntity getBlockEntity(BlockPos pos);

    @Shadow
    public abstract boolean shouldTickBlockPos(BlockPos pos);

    @Shadow
    public abstract RegistryKey<World> getRegistryKey();

    @Shadow
    public abstract DynamicRegistryManager getRegistryManager();


    @Shadow
    public abstract DimensionType getDimension();

    @Override
    public int getEmittedRedstonePower(BlockPos pos, Direction direction) {
//        if (!this.isClient) {
//            Vec3d pos1 = new Vec3d(pos.getX(), pos.getY(), pos.getZ());
//            QuantumRegion region = QuantumEncapsulator.getQuantumRegionOf(pos1, this.getRegistryKey().getValue().toString());
//
//            if (region != null && region.isRewind) {
//                return 0;
//            }
//        }

        return WorldAccess.super.getEmittedRedstonePower(pos, direction);
    }




    @Inject(at = @At(value = "HEAD"), method = "setBlockState(Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/block/BlockState;II)Z")
    private void onSetBlockState(BlockPos pos, BlockState state, int flags, int maxUpdateDepth, CallbackInfoReturnable<Boolean> cir) {
        World world = (World) (Object) this;
       if (!world.isClient()) {

            BlockEntity blockEntity = world.getBlockEntity(pos);

            if (blockEntity == null) {
                return;
            }



            DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(new Vec3d(pos.getX(), pos.getY(), pos.getZ()), world.getRegistryKey().getValue().toString());

            if (region == null || !region.isRewind) {

                NbtCompound nbt = blockEntity.createNbt(world.getRegistryManager());


                MemoryBundle memory = new MemoryBundle(MemoryBundle.MemoryType.BLOCK_ENTITY_UPDATE, world.getRegistryKey(), pos, nbt);

                RewindEngine.remember(world.getRegistryKey().getValue().toString(), region == null ? world.getTime() : region.time, memory);

            }

        }
    }


    @Inject(at = @At(value = "HEAD"), method = "hasRain", cancellable = true)
    private void onHasRain(BlockPos pos, CallbackInfoReturnable<Boolean> info) {

        DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(new Vec3d(pos.getX(), pos.getY(), pos.getZ()), this.getRegistryKey().getValue().toString());

        if (region != null) {
            if (!region.isRaining(this.getDimension())) {
                info.setReturnValue(false);

            } else if (!this.isSkyVisible(pos)) {
                info.setReturnValue(false);
            } else if (this.getTopPosition(Heightmap.Type.MOTION_BLOCKING, pos).getY() > pos.getY()) {
                info.setReturnValue(false);
            } else {
                Biome biome = this.getBiome(pos).value();
                info.setReturnValue(biome.getPrecipitation(pos, this.getSeaLevel()) == Biome.Precipitation.RAIN);
            }

        }


    }

    @WrapWithCondition(
            method = "tickBlockEntities",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/chunk/BlockEntityTickInvoker;tick()V")
    )
    private boolean modifyBlockEntityInvokerTick(BlockEntityTickInvoker instance) {
        if(!this.isClient) {
            return TemporalDisjunctionUnit.shouldTick(instance.getPos(), this.getRegistryKey().getValue().toString());
        }
        return true;
    }
}
