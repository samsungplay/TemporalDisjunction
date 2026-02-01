package com.infiniteplay.temporaldisjunction.mixin.client;

import com.infiniteplay.temporaldisjunction.*;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.sound.Channel;
import net.minecraft.client.sound.SoundInstance;
import net.minecraft.client.sound.SoundSystem;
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
public abstract class WorldMixinClient implements WorldAccess, AutoCloseable {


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
    public void syncWorldEvent(int eventId, BlockPos pos, int data) {
        if (eventId == 1011) {
            SoundSystem soundSystem = ((ISoundManager) MinecraftClient.getInstance().getSoundManager()).getSoundSystem();
            Map<SoundInstance, Channel.SourceManager> sources = ((ISoundSystem) soundSystem).getSources();
            List<SoundInstance> sourceSet = new ArrayList<>(sources.keySet());

            for (int i = 0; i < sourceSet.size(); i++) {
                SoundInstance soundInstance = sourceSet.get(i);
                BlockPos pos1 = new BlockPos((int) Math.floor(soundInstance.getX()), (int) Math.floor(soundInstance.getY()), (int) Math.floor(soundInstance.getZ()));
                if (pos1.equals(pos)) {
                    MinecraftClient.getInstance().getSoundManager().stop(soundInstance);
                }
            }
        }
        WorldAccess.super.syncWorldEvent(eventId, pos, data);
    }


    @Inject(at = @At(value = "HEAD"), method = "setBlockState(Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/block/BlockState;II)Z")
    private void onSetBlockState(BlockPos pos, BlockState state, int flags, int maxUpdateDepth, CallbackInfoReturnable<Boolean> cir) {
        World world = (World) (Object) this;
        if (world.getBlockState(pos).isOf(Blocks.JUKEBOX) && !state.isOf(Blocks.JUKEBOX)) {
            SoundSystem soundSystem = ((ISoundManager) MinecraftClient.getInstance().getSoundManager()).getSoundSystem();

            Map<SoundInstance, Channel.SourceManager> sources = ((ISoundSystem) soundSystem).getSources();
            List<SoundInstance> sourceSet = new ArrayList<>(sources.keySet());


            for (int i = 0; i < sourceSet.size(); i++) {
                SoundInstance soundInstance = sourceSet.get(i);

                BlockPos pos1 = new BlockPos((int) Math.floor(soundInstance.getX()), (int) Math.floor(soundInstance.getY()), (int) Math.floor(soundInstance.getZ()));

                if (pos1.equals(pos) && soundInstance.getId() != Registries.SOUND_EVENT.getId(SoundEvents.BLOCK_WOOD_BREAK)) {
                    MinecraftClient.getInstance().getSoundManager().stop(soundInstance);
                }
            }
        }
    }


    @WrapWithCondition(
            method = "tickBlockEntities",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/chunk/BlockEntityTickInvoker;tick()V")
    )
    private boolean modifyBlockEntityInvokerTick(BlockEntityTickInvoker instance) {
        if(instance.getName().equals("minecraft:daylight_detector")) {
            return true;
        }
        return TemporalDisjunctionUnitClient.shouldTickClient(TemporalDisjunctionMod.currentRenderK, instance.getPos());
    }
}
