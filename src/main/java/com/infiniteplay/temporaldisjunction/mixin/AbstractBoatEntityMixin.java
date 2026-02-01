package com.infiniteplay.temporaldisjunction.mixin;

import com.infiniteplay.temporaldisjunction.TemporalDisjunctionMod;
import net.minecraft.entity.vehicle.AbstractBoatEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AbstractBoatEntity.class)
public class AbstractBoatEntityMixin {
    @Inject(at=@At(value="HEAD"), method="tick", cancellable = true)
    private void onTick(CallbackInfo info) {
        TemporalDisjunctionMod.handleTicks(info);
    }
}
