package com.infiniteplay.temporaldisjunction.mixin;

import net.minecraft.server.world.ChunkTicket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(ChunkTicket.class)
public interface IChunkTicket {
    @Accessor
    long getTicksLeft();
}
