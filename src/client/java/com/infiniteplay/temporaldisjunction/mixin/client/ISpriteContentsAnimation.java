package com.infiniteplay.temporaldisjunction.mixin.client;

import net.minecraft.client.texture.SpriteContents;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.List;

@Mixin(SpriteContents.Animation.class)
public interface ISpriteContentsAnimation {
    @Accessor("frames")
    List<SpriteContents.AnimationFrame> getFrames();

    @Accessor("frames")
    @Mutable
    void setFrames(List<SpriteContents.AnimationFrame> frames);
}
