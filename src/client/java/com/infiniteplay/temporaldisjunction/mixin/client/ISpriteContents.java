package com.infiniteplay.temporaldisjunction.mixin.client;

import net.minecraft.client.texture.SpriteContents;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(SpriteContents.class)
public interface ISpriteContents {
    @Accessor("animation")
    SpriteContents.Animation getAnimation();
}
