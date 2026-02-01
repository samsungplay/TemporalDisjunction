package com.infiniteplay.temporaldisjunction.mixin.client;


import net.minecraft.client.sound.SoundLoader;
import net.minecraft.client.sound.StaticSound;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.Map;
import java.util.concurrent.CompletableFuture;

@Mixin(SoundLoader.class)
public interface ISoundLoader {

    @Accessor
    Map<Identifier, CompletableFuture<StaticSound>> getLoadedSounds();
}
