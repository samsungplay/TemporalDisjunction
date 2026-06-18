package com.infiniteplay.temporaldisjunction.mixin.client;

import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.client.renderer.texture.TickableTexture;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.Set;

@Mixin(TextureManager.class)
public interface ITextureManager {
    @Accessor("tickableTextures")
    Set<TickableTexture> getTickListeners();
}
