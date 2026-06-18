package com.infiniteplay.temporaldisjunction.mixin.client;

import com.infiniteplay.temporaldisjunction.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MouseHandler.class)
public class MouseMixin {

    @Shadow @Final private Minecraft minecraft;

    @Inject(at=@At(value="HEAD"), method="handleAccumulatedMovement", cancellable = true)
    private void tick(CallbackInfo info) {
        if(minecraft.player != null) {
            Vec3 pos = minecraft.player.position();
            DisjunctionField region = TemporalDisjunctionUnitClient.getDisjunctionFieldOfClient(pos);
            if(region != null && region.isRewind && !TemporalDisjunctionUnitClient.isPlayerImmune(minecraft.player)) {
                info.cancel();
            }
        }

    }

}
