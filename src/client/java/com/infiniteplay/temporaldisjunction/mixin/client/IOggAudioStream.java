package com.infiniteplay.temporaldisjunction.mixin.client;


import net.minecraft.client.sounds.JOrbisAudioStream;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.io.InputStream;

@Mixin(JOrbisAudioStream.class)
public interface IOggAudioStream {

    @Accessor("input")
    InputStream getInputStream();
}
