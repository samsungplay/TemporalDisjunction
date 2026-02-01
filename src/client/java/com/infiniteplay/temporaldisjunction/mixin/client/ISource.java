package com.infiniteplay.temporaldisjunction.mixin.client;


import net.minecraft.client.sound.AudioStream;
import net.minecraft.client.sound.Source;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(Source.class)
public interface ISource {

    @Accessor
    int getPointer();

    @Accessor
    AudioStream getStream();


}
