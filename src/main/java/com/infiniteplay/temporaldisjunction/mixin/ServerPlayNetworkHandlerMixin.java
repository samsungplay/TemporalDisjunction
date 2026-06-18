package com.infiniteplay.temporaldisjunction.mixin;

import com.infiniteplay.temporaldisjunction.BeaconPropertyDelegate;
import com.infiniteplay.temporaldisjunction.DisjunctionField;
import com.infiniteplay.temporaldisjunction.MemoryBundle;
import com.infiniteplay.temporaldisjunction.RewindEngine;
import com.infiniteplay.temporaldisjunction.SharedRegionClockManager;
import com.infiniteplay.temporaldisjunction.TemporalDisjunctionUnit;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.game.ServerboundSetBeaconPacket;
import net.minecraft.network.protocol.game.ServerboundSetCommandBlockPacket;
import net.minecraft.network.protocol.game.ServerboundSetJigsawBlockPacket;
import net.minecraft.network.protocol.game.ServerboundSetStructureBlockPacket;
import net.minecraft.network.protocol.game.ServerboundSignUpdatePacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.FilteredText;
import net.minecraft.server.network.ServerCommonPacketListenerImpl;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.BeaconMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

@Mixin(ServerGamePacketListenerImpl.class)
public abstract class ServerPlayNetworkHandlerMixin extends ServerCommonPacketListenerImpl {

    @Shadow public ServerPlayer player;


    @Unique
    private ServerboundSetStructureBlockPacket structureBlockPacket;

    public ServerPlayNetworkHandlerMixin(MinecraftServer server, Connection connection, CommonListenerCookie cookie) {
        super(server, connection, cookie);
    }

    @Unique
    private void snapshotBlockEntity(BlockPos pos) {
        ServerLevel level = this.player.level();
        if (!level.isLoaded(pos)) {
            return;
        }

        BlockEntity blockEntity = level.getBlockEntity(pos);
        if (blockEntity == null) {
            return;
        }

        String dimension = level.dimension().identifier().toString();
        Vec3 eventPos = Vec3.atLowerCornerOf(pos);
        CompoundTag nbt = blockEntity.saveWithFullMetadata(level.registryAccess());

        DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(eventPos, dimension);
        if (region == null || !region.isRewind) {
            long time = region == null ? level.getGameTime() : region.time;
            MemoryBundle memory = new MemoryBundle(
                    MemoryBundle.MemoryType.BLOCK_ENTITY_UPDATE,
                    level.dimension(),
                    pos,
                    nbt
            );
            RewindEngine.remember(dimension, time, memory);
        }
    }

    @Inject(
            method = "handleSetBeaconPacket",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/network/protocol/PacketUtils;ensureRunningOnSameThread(Lnet/minecraft/network/protocol/Packet;Lnet/minecraft/network/PacketListener;Lnet/minecraft/server/level/ServerLevel;)V",
                    shift = At.Shift.AFTER
            )
    )
    private void onUpdateBeacon(ServerboundSetBeaconPacket packet, CallbackInfo ci) {
        AbstractContainerMenu menu = this.player.containerMenu;
        if (menu instanceof BeaconMenu beaconMenu) {
            if (!menu.stillValid(this.player)) {
                return;
            }

            ContainerData beaconData = ((BeaconMenuAccessor) beaconMenu).temporaldisjunction$getBeaconData();
            if (beaconData instanceof BeaconPropertyDelegate beaconPropertyDelegate) {
                snapshotBlockEntity(beaconPropertyDelegate.getBlockPos());
            }
        }
    }

    @Inject(
            method = "handleSetStructureBlock",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/network/protocol/PacketUtils;ensureRunningOnSameThread(Lnet/minecraft/network/protocol/Packet;Lnet/minecraft/network/PacketListener;Lnet/minecraft/server/level/ServerLevel;)V",
                    shift = At.Shift.AFTER
            )
    )
    private void onUpdateStructureBlock(ServerboundSetStructureBlockPacket packet, CallbackInfo ci) {
        this.structureBlockPacket = packet;
        if (!this.player.canUseGameMasterBlocks() && !packet.getData().startsWith("tdu@")) {
            return;
        }
        snapshotBlockEntity(packet.getPos());
    }

    @ModifyExpressionValue(
            method = "handleSetStructureBlock",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/server/level/ServerPlayer;canUseGameMasterBlocks()Z"
            )
    )
    private boolean alwaysAllowStructureBlock(boolean original) {
        return original || (this.structureBlockPacket != null && this.structureBlockPacket.getData().startsWith("tdu@"));
    }

    @Inject(
            method = "handleSetJigsawBlock",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/network/protocol/PacketUtils;ensureRunningOnSameThread(Lnet/minecraft/network/protocol/Packet;Lnet/minecraft/network/PacketListener;Lnet/minecraft/server/level/ServerLevel;)V",
                    shift = At.Shift.AFTER
            )
    )
    private void onUpdateJigsawBlock(ServerboundSetJigsawBlockPacket packet, CallbackInfo ci) {
        if (!this.player.canUseGameMasterBlocks()) {
            return;
        }
        snapshotBlockEntity(packet.getPos());
    }

    @Inject(
            method = "handleSetCommandBlock",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/network/protocol/PacketUtils;ensureRunningOnSameThread(Lnet/minecraft/network/protocol/Packet;Lnet/minecraft/network/PacketListener;Lnet/minecraft/server/level/ServerLevel;)V",
                    shift = At.Shift.AFTER
            )
    )
    private void onUpdateCommandBlock(ServerboundSetCommandBlockPacket packet, CallbackInfo ci) {
        if (!this.player.canUseGameMasterBlocks()) {
            return;
        }
        snapshotBlockEntity(packet.getPos());
    }

    @Inject(
            method = "updateSignText",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/level/block/entity/SignBlockEntity;updateSignText(Lnet/minecraft/world/entity/player/Player;ZLjava/util/List;)V"
            )
    )
    private void onUpdateSign(ServerboundSignUpdatePacket packet, List<FilteredText> filteredText, CallbackInfo ci) {
        snapshotBlockEntity(packet.getPos());
    }

    @WrapWithCondition(
            method = "tickPlayer",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/server/level/ServerPlayer;doTick()V"
            )
    )
    private boolean temporaldisjunction$gatePlayerTick(ServerPlayer player) {
        DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(
                player.position(),
                player.level().dimension().identifier().toString()
        );

        if (TemporalDisjunctionUnit.isPlayerImmune(player)) {
            return SharedRegionClockManager.getClock(1.0f).shouldRun();
        }

        float timeMultiplier = region == null ? 1.0f : region.getTimeMultiplier();
        return SharedRegionClockManager.getClock(timeMultiplier).shouldRun();
    }
}
