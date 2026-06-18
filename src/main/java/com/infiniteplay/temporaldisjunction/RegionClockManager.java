package com.infiniteplay.temporaldisjunction;

import com.infiniteplay.temporaldisjunction.packets.RegionClockS2CPacket;
import io.netty.buffer.Unpooled;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.game.ClientboundUpdateMobEffectPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.level.gamerules.GameRules;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class RegionClockManager {
    private static FriendlyByteBuf newBuffer() {
        return new FriendlyByteBuf(Unpooled.buffer());
    }

    public static void tick(MinecraftServer server) {
        for (Map.Entry<String, ConcurrentHashMap<String, DisjunctionField>> dimensionEntry : TemporalDisjunctionUnit.dimensionRegionsServerMap.entrySet()) {
            ServerLevel level = server.getLevel(
                    ResourceKey.create(Registries.DIMENSION, Identifier.parse(dimensionEntry.getKey()))
            );
            if (level == null) {
                continue;
            }

            boolean advanceTime = (Boolean) level.getGameRules().get(GameRules.ADVANCE_TIME);
            for (DisjunctionField region : dimensionEntry.getValue().values()) {
                initializeRegionTime(server, region);

                if (!SharedRegionClockManager.getClock(region.getTimeMultiplier()).shouldRun()) {
                    continue;
                }

                if (!region.isRewind) {
                    region.time++;
                    if (advanceTime) {
                        region.timeOfDay++;
                    }
                } else {
                    region.time--;
                    if (advanceTime) {
                        region.timeOfDay--;
                        if (region.timeOfDay < 0) {
                            region.timeOfDay = 24000;
                        }
                    }
                    region.rewindTick();
                }
            }
        }
    }

    public static void sync(MinecraftServer server) {
        for (ConcurrentHashMap<String, DisjunctionField> regions : TemporalDisjunctionUnit.dimensionRegionsServerMap.values()) {
            for (DisjunctionField region : regions.values()) {
                for (ServerPlayer player : PlayerLookup.all(server)) {
                    send(player, region);
                }
            }
        }
    }

    public static void sync(ServerPlayer player) {
        for (ConcurrentHashMap<String, DisjunctionField> regions : TemporalDisjunctionUnit.dimensionRegionsServerMap.values()) {
            for (DisjunctionField region : regions.values()) {
                send(player, region);
            }
        }
    }

    private static void initializeRegionTime(MinecraftServer server, DisjunctionField region) {
        ServerLevel level = server.getLevel(
                ResourceKey.create(Registries.DIMENSION, Identifier.parse(region.dimension))
        );
        if (level == null) {
            return;
        }

        if (region.time == 0) {
            region.time = region.isRewind ? level.getGameTime() + 1L : level.getGameTime();
            region.timeOfDay = level.getOverworldClockTime();
        }
    }

    private static void send(ServerPlayer player, DisjunctionField region) {
        FriendlyByteBuf packet = newBuffer();
        packet.writeUtf(region.id);
        packet.writeUtf(region.dimension);
        packet.writeLong(region.time);
        packet.writeLong(region.timeOfDay);
        ServerPlayNetworking.send(player, new RegionClockS2CPacket(packet));

        DisjunctionField playerRegion = TemporalDisjunctionUnit.getDisjunctionFieldOf(
                player.position(),
                player.level().dimension().identifier().toString()
        );
        if (playerRegion != region) {
            return;
        }

        for (MobEffectInstance effect : player.getActiveEffects()) {
            player.connection.send(new ClientboundUpdateMobEffectPacket(player.getId(), effect, false));
        }
    }
}
