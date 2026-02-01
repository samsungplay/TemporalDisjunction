package com.infiniteplay.temporaldisjunction.mixin;

import com.infiniteplay.temporaldisjunction.*;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.inventory.Inventory;
import net.minecraft.item.ItemStack;
import net.minecraft.network.ClientConnection;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.s2c.play.*;
import net.minecraft.registry.RegistryKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.PlayerManager;
import net.minecraft.server.network.ConnectedClientData;
import net.minecraft.server.network.ServerPlayNetworkHandler;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.world.World;
import net.minecraft.world.level.ServerWorldProperties;
import net.minecraft.world.rule.GameRules;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Iterator;
import java.util.List;

import static com.infiniteplay.temporaldisjunction.TemporalDisjunctionUnit.getDisjunctionFieldOf;

@Mixin(PlayerManager.class)
public class PlayerManagerMixin {

    @Shadow
    @Final
    private List<ServerPlayerEntity> players;

    @Shadow
    @Final
    private MinecraftServer server;

    @Inject(at = @At(value = "HEAD"), method = "remove")
    private void onPlayerDisconnect(ServerPlayerEntity player, CallbackInfo info) {

        TemporalDisjunctionUnit.clearAllRegionsFor(player);

        Inventory playerInventory = player.getInventory();
        for(int i=0; i<playerInventory.size(); i++) {
            ItemStack stack = playerInventory.getStack(i);
            if(stack.isOf(ModItems.MTDU)) {
                String fieldId = stack.getOrDefault(ModComponents.FIELD_ID, "");
                if(!fieldId.isEmpty()) {
                    ModUtils.playSound(player.getEntityWorld(), ModSounds.ERROR_SOUND, player.getBlockPos());
                    TemporalDisjunctionUnit.deEncapsulateRegionServer(fieldId);
                    stack.set(ModComponents.FIELD_ID, "");
                }
            }
        }
        for(SharedRegionClock clock : SharedRegionClockManager.clockMap.values()) {
            clock.removeCustomAccumulator("PHANTOM_SPAWNER@" + player.getUuidAsString());
        }

        TemporalDisjunctionMod.LOGGER.info("player left. player " + player.getName() + "'s client regions / MTDU regions cleared.");

    }


    @Inject(at = @At(value = "TAIL"), method = "onPlayerConnect")
    private void onPlayerConnect(ClientConnection connection, ServerPlayerEntity player, ConnectedClientData clientData, CallbackInfo info) {

        TemporalDisjunctionUnit.syncFieldsData(player);
        TemporalDisjunctionMod.LOGGER.info("synchronized all regions");

        DisjunctionField region = getDisjunctionFieldOf(player.getEntityPos(), player.getEntityWorld().getRegistryKey().getValue().toString());

        if (region == null || !region.isRewind) {
            long time = region == null ? player.getEntityWorld().getTime() : region.time;

            MemoryBundle memory = new MemoryBundle(MemoryBundle.MemoryType.PLAYER_JOIN, player.getUuid(), player.getEntityPos(), player.getEntityWorld().getRegistryKey());

            RewindEngine.remember(player.getEntityWorld().getRegistryKey().getValue().toString(), time, memory);

        }

    }

    private float lastValue = 0;

    @Inject(at = @At(value = "HEAD"), method = "sendToDimension")
    private void onSendToDimension(Packet<?> packet, RegistryKey<World> dimension, CallbackInfo info) {

        if (packet instanceof GameStateChangeS2CPacket && (((GameStateChangeS2CPacket) packet).getReason() == GameStateChangeS2CPacket.RAIN_GRADIENT_CHANGED || ((GameStateChangeS2CPacket) packet).getReason() == GameStateChangeS2CPacket.RAIN_STARTED || ((GameStateChangeS2CPacket) packet).getReason() == GameStateChangeS2CPacket.RAIN_STOPPED || ((GameStateChangeS2CPacket) packet).getReason() == GameStateChangeS2CPacket.THUNDER_GRADIENT_CHANGED)) {

            ServerWorld world = server.getWorld(dimension);


            long time = world.getTime();

            if (lastValue != 1.0 || ((GameStateChangeS2CPacket) packet).getValue() != 1.0) {

                ServerWorldProperties worldProperties = ((IServerWorld) world).getWorldProperties();
                MemoryBundle memory = new MemoryBundle(MemoryBundle.MemoryType.GAME_STATE_UPDATE, world.getRegistryKey(), ((GameStateChangeS2CPacket) packet), worldProperties.getClearWeatherTime(), worldProperties.getRainTime(), worldProperties.getThunderTime(), null);

                RewindEngine.remember(world.getRegistryKey().getValue().toString(), time, memory);
//                TemporalDisjunctionMod.LOGGER.info("weather state memory saved:" + ((GameStateChangeS2CPacket) packet).getValue() + "," + ((GameStateChangeS2CPacket) packet).getReason());

            }

            lastValue = ((GameStateChangeS2CPacket) packet).getValue();


        }

    }

    @WrapOperation(
            method = "sendToDimension",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/server/network/ServerPlayNetworkHandler;sendPacket(Lnet/minecraft/network/packet/Packet;)V")
    )
    private void modifySendPacket(ServerPlayNetworkHandler serverPlayNetworkHandler, Packet packet, Operation<Void> original) {
        ServerPlayerEntity serverPlayerEntity = serverPlayNetworkHandler.player;
        DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(serverPlayerEntity.getEntityPos(), serverPlayerEntity.getEntityWorld().getRegistryKey().getValue().toString());

        if (region != null && packet instanceof GameStateChangeS2CPacket && (((GameStateChangeS2CPacket) packet).getReason() == GameStateChangeS2CPacket.RAIN_GRADIENT_CHANGED || ((GameStateChangeS2CPacket) packet).getReason() == GameStateChangeS2CPacket.RAIN_STARTED || ((GameStateChangeS2CPacket) packet).getReason() == GameStateChangeS2CPacket.RAIN_STOPPED || ((GameStateChangeS2CPacket) packet).getReason() == GameStateChangeS2CPacket.THUNDER_GRADIENT_CHANGED)) {
            return;
        }

        if (packet instanceof WorldTimeUpdateS2CPacket) {
            original.call(serverPlayNetworkHandler, region != null ? new WorldTimeUpdateS2CPacket(region.time, region.timeOfDay, serverPlayerEntity.getEntityWorld().getGameRules().getValue(GameRules.ADVANCE_TIME)) : packet);
        }
        else {
            original.call(serverPlayNetworkHandler, packet);
        }
    }


}
