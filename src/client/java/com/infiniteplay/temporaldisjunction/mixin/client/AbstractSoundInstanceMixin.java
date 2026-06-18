package com.infiniteplay.temporaldisjunction.mixin.client;

import net.minecraft.client.resources.sounds.AbstractSoundInstance;
import net.minecraft.client.resources.sounds.Sound;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(AbstractSoundInstance.class)
public class AbstractSoundInstanceMixin {


    @Shadow protected Sound sound;

    @Shadow protected float volume;

    @Shadow protected float pitch;

    @Inject(at=@At(value="HEAD"),method="getVolume",cancellable = true)
    private void onGetVolume(CallbackInfoReturnable<Float> info) {
        if(this.sound == null) {
            info.setReturnValue(this.volume);
        }
    }

    @Inject(at=@At(value="HEAD"),method="getPitch",cancellable = true)
    private void onGetPitch(CallbackInfoReturnable<Float> info) {
        if(this.sound == null) {
            info.setReturnValue(this.pitch);
        }
    }

}
