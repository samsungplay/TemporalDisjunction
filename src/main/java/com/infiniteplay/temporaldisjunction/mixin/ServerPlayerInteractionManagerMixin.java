package com.infiniteplay.temporaldisjunction.mixin;

import com.infiniteplay.temporaldisjunction.DisjunctionField;
import com.infiniteplay.temporaldisjunction.MemoryBundle;
import com.infiniteplay.temporaldisjunction.RewindEngine;
import com.infiniteplay.temporaldisjunction.TemporalDisjunctionUnit;
import com.infiniteplay.temporaldisjunction.sound.ServerSoundTimeline;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.protocol.game.ClientboundGameEventPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerPlayerGameMode;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ServerPlayerGameMode.class)
public abstract class ServerPlayerInteractionManagerMixin {

    @Shadow @Final protected ServerPlayer player;

    @Shadow protected ServerLevel level;

    @Shadow
    public abstract GameType getGameModeForPlayer();

    @Unique
    private final ThreadLocal<BlockState> temporaldisjunction$destroyedState = new ThreadLocal<>();

    @Inject(at = @At("HEAD"), method = "destroyBlock")
    private void temporaldisjunction$captureDestroyedState(
            BlockPos position,
            CallbackInfoReturnable<Boolean> info
    ) {
        temporaldisjunction$destroyedState.set(level.getBlockState(position));
    }

    @Inject(at = @At("RETURN"), method = "destroyBlock")
    private void temporaldisjunction$captureBreakSound(
            BlockPos position,
            CallbackInfoReturnable<Boolean> info
    ) {
        BlockState state = temporaldisjunction$destroyedState.get();
        temporaldisjunction$destroyedState.remove();
        if (!info.getReturnValueZ() || state == null || state.isAir()) {
            return;
        }
        SoundType soundType = state.getSoundType();
        ServerSoundTimeline.capture(
                level,
                player,
                null,
                Vec3.atCenterOf(position),
                BuiltInRegistries.SOUND_EVENT.wrapAsHolder(soundType.getBreakSound()),
                SoundSource.BLOCKS,
                (soundType.getVolume() + 1.0F) * 0.5F,
                soundType.getPitch() * 0.8F,
                level.getRandom().nextLong()
        );
    }

    @Inject(at = @At("HEAD"), method = "changeGameModeForPlayer")
    private void onChangeGameMode(GameType gameMode, CallbackInfoReturnable<Boolean> info) {
        String dimension = level.dimension().identifier().toString();
        DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(player.position(), dimension);

        if (region == null || !region.isRewind) {
            long time = region == null ? level.getGameTime() : region.time;
            MemoryBundle memory = new MemoryBundle(
                    MemoryBundle.MemoryType.GAME_STATE_UPDATE,
                    level.dimension(),
                    new ClientboundGameEventPacket(ClientboundGameEventPacket.CHANGE_GAME_MODE, gameMode.getId()),
                    player.getUUID(),
                    player.position(),
                    getGameModeForPlayer()
            );

            RewindEngine.remember(dimension, time, memory);
        }
    }
}
