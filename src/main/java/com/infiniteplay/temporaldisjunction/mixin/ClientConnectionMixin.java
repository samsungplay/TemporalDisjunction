package com.infiniteplay.temporaldisjunction.mixin;

import com.infiniteplay.temporaldisjunction.TemporalDisjunctionMod;
import com.infiniteplay.temporaldisjunction.SharedRegionClockManager;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import io.netty.channel.Channel;
import net.fabricmc.api.EnvType;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.network.ClientConnection;
import net.minecraft.network.handler.PacketSizeLogger;
import net.minecraft.network.listener.TickablePacketListener;
import net.minecraft.server.network.ServerPlayNetworkHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ClientConnection.class)
public abstract class ClientConnectionMixin {

    @Shadow public abstract void tick();

    @Unique
    private boolean shouldNormalTick() {
        return (TemporalDisjunctionMod.instance.serverInstance != null &&
                SharedRegionClockManager.getClock(1.0f).shouldRun());
    }

    @WrapWithCondition(
            method = "tick",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/network/ClientConnection;handleQueuedTasks()V")
    )
    private boolean wrapHandleQueuedTasks(ClientConnection instance) {
        return shouldNormalTick();
    }

    @WrapWithCondition(
            method = "tick",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/network/ClientConnection;handleDisconnection()V")
    )
    private boolean wrapHandleDisconnection(ClientConnection instance) {
        return shouldNormalTick();
    }

    @WrapWithCondition(
            method = "tick",
            at = @At(value = "INVOKE", target = "Lio/netty/channel/Channel;flush()Lio/netty/channel/Channel;")
    )
    private boolean wrapFlush(Channel channel) {
        return shouldNormalTick();
    }

    @WrapWithCondition(
            method = "tick",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/network/ClientConnection;updateStats()V")
    )
    private boolean wrapUpdateStats(ClientConnection instance) {
        return shouldNormalTick();
    }

    @WrapWithCondition(
            method = "tick",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/network/handler/PacketSizeLogger;push()V")
    )
    private boolean wrapPush(PacketSizeLogger logger) {
        return shouldNormalTick();
    }

}
