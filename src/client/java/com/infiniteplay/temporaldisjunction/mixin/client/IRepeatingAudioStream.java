package com.infiniteplay.temporaldisjunction.mixin.client;


import net.minecraft.client.sound.RepeatingAudioStream;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.io.BufferedInputStream;

@Mixin(RepeatingAudioStream.class)
public interface IRepeatingAudioStream {

    @Accessor
    BufferedInputStream getInputStream();
}
