package com.infiniteplay.temporaldisjunction.mixin;

import com.infiniteplay.temporaldisjunction.RewindEngine;
import com.infiniteplay.temporaldisjunction.MemoryBundle;
import com.infiniteplay.temporaldisjunction.TemporalDisjunctionUnit;
import com.infiniteplay.temporaldisjunction.DisjunctionField;
import net.minecraft.network.packet.s2c.play.GameStateChangeS2CPacket;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.network.ServerPlayerInteractionManager;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.world.GameMode;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ServerPlayerInteractionManager.class)
public class ServerPlayerInteractionManagerMixin {

    @Shadow @Final protected ServerPlayerEntity player;

    @Shadow protected ServerWorld world;

    @Inject(at=@At(value="HEAD"),method="changeGameMode")
    private void onChangeGameMode(GameMode gameMode, CallbackInfoReturnable<Boolean> info) {

        DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(player.getEntityPos(),world.getRegistryKey().getValue().toString());

        if(region == null || !region.isRewind) {
            long time = region == null ? world.getTime() : region.time;

            MemoryBundle memory = new MemoryBundle(MemoryBundle.MemoryType.GAME_STATE_UPDATE,world.getRegistryKey(),new GameStateChangeS2CPacket(GameStateChangeS2CPacket.GAME_MODE_CHANGED,gameMode.getIndex()),player.getUuid(),player.getEntityPos(),player.interactionManager.getGameMode());

            RewindEngine.remember(world.getRegistryKey().getValue().toString(),time,memory);

        }
    }
}
