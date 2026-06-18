package com.infiniteplay.temporaldisjunction.mixin.client;

import com.infiniteplay.temporaldisjunction.TemporalDisjunctionUnitClient;
import net.minecraft.client.ClientClockManager;
import net.minecraft.core.Holder;
import net.minecraft.world.clock.WorldClock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ClientClockManager.class)
public class ClientClockManagerMixin {
    @Inject(method = "getTotalTicks", at = @At("HEAD"), cancellable = true)
    private void temporaldisjunction$getRegionClockTicks(
            Holder<WorldClock> clock,
            CallbackInfoReturnable<Long> cir
    ) {
        Long regionTime = TemporalDisjunctionUnitClient.getRegionClockTimeForRender(clock);
        if (regionTime != null) {
            cir.setReturnValue(regionTime);
        }
    }
}
