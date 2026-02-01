package com.infiniteplay.temporaldisjunction.mixin;

import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.world.tick.TickManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(TickManager.class)
public class TickManagerMixin {
    @Inject(at=@At(value="HEAD"), method="shouldTick", cancellable = true)
    private void shouldTick(CallbackInfoReturnable<Boolean> cir) {
        cir.setReturnValue(true);
    }
}
