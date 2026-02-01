package com.infiniteplay.temporaldisjunction.mixin;

import net.minecraft.server.world.ChunkHolder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(ChunkHolder.class)
public interface IChunkHolder {

    @Accessor
    ChunkHolder.PlayersWatchingChunkProvider getPlayersWatchingChunkProvider();


}
