package com.infiniteplay.temporaldisjunction.mixin.client;


import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.entity.player.BlockBreakingInfo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(WorldRenderer.class)
public interface IWorldRenderer {

    @Accessor
    int getTicks();

    @Accessor
    Int2ObjectMap<BlockBreakingInfo> getBlockBreakingInfos();

    @Accessor
    void setTicks(int ticks);

    @Invoker("removeBlockBreakingInfo")
    void invokeRemoveBlockBreakingInfo(BlockBreakingInfo info);
}
