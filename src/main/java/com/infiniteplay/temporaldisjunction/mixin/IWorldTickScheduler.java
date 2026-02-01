package com.infiniteplay.temporaldisjunction.mixin;

import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import net.minecraft.world.tick.WorldTickScheduler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(WorldTickScheduler.class)
public interface IWorldTickScheduler {
    @Accessor
    Long2ObjectMap getChunkTickSchedulers();
}
