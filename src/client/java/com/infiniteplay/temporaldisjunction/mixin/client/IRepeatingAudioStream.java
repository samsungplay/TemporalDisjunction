package com.infiniteplay.temporaldisjunction.mixin.client;


import net.minecraft.client.sounds.LoopingAudioStream;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.io.BufferedInputStream;

@Mixin(LoopingAudioStream.class)
public interface IRepeatingAudioStream {

    @Accessor("bufferedInputStream")
    BufferedInputStream getInputStream();
}
