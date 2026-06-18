package com.infiniteplay.temporaldisjunction.mixin.client;

import net.minecraft.client.renderer.texture.SpriteContents;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(SpriteContents.class)
public interface ISpriteContents {
    @Accessor("animatedTexture")
    SpriteContents.AnimatedTexture getAnimation();
}
