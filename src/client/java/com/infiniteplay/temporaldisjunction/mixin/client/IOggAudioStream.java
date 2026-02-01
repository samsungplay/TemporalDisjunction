package com.infiniteplay.temporaldisjunction.mixin.client;


import net.minecraft.client.sound.OggAudioStream;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.io.InputStream;

@Mixin(OggAudioStream.class)
public interface IOggAudioStream {

    @Accessor
    InputStream getInputStream();
}
