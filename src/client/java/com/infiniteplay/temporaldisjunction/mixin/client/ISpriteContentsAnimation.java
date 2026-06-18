package com.infiniteplay.temporaldisjunction.mixin.client;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.List;

@Mixin(targets = "net.minecraft.client.renderer.texture.SpriteContents$AnimatedTexture")
public interface ISpriteContentsAnimation {
    @Accessor("frames")
    List<?> getFrames();

    @Accessor("frames")
    @Mutable
    void setFrames(List<?> frames);
}
