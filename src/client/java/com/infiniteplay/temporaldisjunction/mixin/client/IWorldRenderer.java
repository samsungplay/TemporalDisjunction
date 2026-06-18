package com.infiniteplay.temporaldisjunction.mixin.client;


import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.server.level.BlockDestructionProgress;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(LevelRenderer.class)
public interface IWorldRenderer {

    @Accessor
    int getTicks();

    @Accessor("destroyingBlocks")
    Int2ObjectMap<BlockDestructionProgress> getBlockBreakingInfos();

    @Accessor
    void setTicks(int ticks);

    @Invoker("removeProgress")
    void invokeRemoveBlockBreakingInfo(BlockDestructionProgress info);
}
