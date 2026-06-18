package com.infiniteplay.temporaldisjunction.mixin;

import com.infiniteplay.temporaldisjunction.DisjunctionField;
import com.infiniteplay.temporaldisjunction.MemoryBundle;
import com.infiniteplay.temporaldisjunction.RewindEngine;
import com.infiniteplay.temporaldisjunction.SharedRegionClock;
import com.infiniteplay.temporaldisjunction.SharedRegionClockManager;
import com.infiniteplay.temporaldisjunction.TemporalDisjunctionMod;
import com.infiniteplay.temporaldisjunction.TemporalDisjunctionUnit;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundGameEventPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.server.players.PlayerList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerList.class)
public class PlayerManagerMixin {
    @Inject(at = @At("HEAD"), method = "remove")
    private void onPlayerDisconnect(ServerPlayer player, CallbackInfo info) {
        TemporalDisjunctionUnit.clearAllRegionsFor(player);
        TemporalDisjunctionUnit.clearMTDURegionsFor(player);

        for (SharedRegionClock clock : SharedRegionClockManager.clockMap.values()) {
            clock.removeCustomAccumulator("PHANTOM_SPAWNER@" + player.getStringUUID());
        }

        TemporalDisjunctionMod.LOGGER.info("player left. player " + player.getName() + "'s client regions / MTDU regions cleared.");
    }

    @Inject(at = @At("TAIL"), method = "placeNewPlayer")
    private void onPlayerConnect(Connection connection, ServerPlayer player, CommonListenerCookie cookie, CallbackInfo info) {
        TemporalDisjunctionUnit.clearAllRegionsFor(player);
        TemporalDisjunctionUnit.clearMTDURegionsFor(player);
        TemporalDisjunctionUnit.syncFieldsData(player);
        TemporalDisjunctionUnit.sendTimeSync(player);
        TemporalDisjunctionMod.LOGGER.info("synchronized all regions");

        String dimension = player.level().dimension().identifier().toString();
        DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(player.position(), dimension);

        if (region == null || !region.isRewind) {
            long time = region == null ? player.level().getGameTime() : region.time;
            MemoryBundle memory = new MemoryBundle(
                    MemoryBundle.MemoryType.PLAYER_JOIN,
                    player.getUUID(),
                    player.position(),
                    player.level().dimension()
            );
            RewindEngine.remember(dimension, time, memory);
        }
    }

    @WrapOperation(
            method = "broadcastAll(Lnet/minecraft/network/protocol/Packet;Lnet/minecraft/resources/ResourceKey;)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/server/network/ServerGamePacketListenerImpl;send(Lnet/minecraft/network/protocol/Packet;)V")
    )
    private void modifySendPacket(ServerGamePacketListenerImpl handler, Packet<?> packet, Operation<Void> original) {
        temporaldisjunction$sendPossiblyModifiedPacket(handler, packet, original);
    }

    @WrapOperation(
            method = "broadcastAll(Lnet/minecraft/network/protocol/Packet;)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/server/network/ServerGamePacketListenerImpl;send(Lnet/minecraft/network/protocol/Packet;)V")
    )
    private void modifySendPacketToAll(ServerGamePacketListenerImpl handler, Packet<?> packet, Operation<Void> original) {
        temporaldisjunction$sendPossiblyModifiedPacket(handler, packet, original);
    }

    @Unique
    private void temporaldisjunction$sendPossiblyModifiedPacket(ServerGamePacketListenerImpl handler, Packet<?> packet, Operation<Void> original) {
        ServerPlayer player = handler.player;
        DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(
                player.position(),
                player.level().dimension().identifier().toString()
        );

        if (region != null && packet instanceof ClientboundGameEventPacket gameEventPacket
                && temporaldisjunction$isWeatherPacket(gameEventPacket)) {
            return;
        }

        original.call(handler, packet);
    }

    @Unique
    private boolean temporaldisjunction$isWeatherPacket(ClientboundGameEventPacket packet) {
        return packet.getEvent() == ClientboundGameEventPacket.RAIN_LEVEL_CHANGE
                || packet.getEvent() == ClientboundGameEventPacket.START_RAINING
                || packet.getEvent() == ClientboundGameEventPacket.STOP_RAINING
                || packet.getEvent() == ClientboundGameEventPacket.THUNDER_LEVEL_CHANGE;
    }
}
