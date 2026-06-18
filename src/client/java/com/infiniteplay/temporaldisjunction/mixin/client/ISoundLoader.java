package com.infiniteplay.temporaldisjunction.mixin.client;


import net.minecraft.client.sounds.SoundBufferLibrary;
import net.minecraft.resources.Identifier;
import com.mojang.blaze3d.audio.SoundBuffer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.Map;
import java.util.concurrent.CompletableFuture;

@Mixin(SoundBufferLibrary.class)
public interface ISoundLoader {

    @Accessor("cache")
    Map<Identifier, CompletableFuture<SoundBuffer>> getLoadedSounds();
}
