package com.infiniteplay.temporaldisjunction.mixin.client;


import com.mojang.blaze3d.audio.Channel;
import net.minecraft.client.sounds.AudioStream;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(Channel.class)
public interface ISource {

    @Accessor("source")
    int getPointer();

    @Accessor("stream")
    AudioStream getStream();


}
