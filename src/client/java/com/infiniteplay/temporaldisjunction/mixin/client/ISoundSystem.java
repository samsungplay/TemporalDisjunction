package com.infiniteplay.temporaldisjunction.mixin.client;


import net.minecraft.client.sound.Channel;
import net.minecraft.client.sound.SoundInstance;
import net.minecraft.client.sound.SoundSystem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.Map;

@Mixin(SoundSystem.class)
public interface ISoundSystem {

    @Accessor
    Map<SoundInstance, Channel.SourceManager> getSources();

}
