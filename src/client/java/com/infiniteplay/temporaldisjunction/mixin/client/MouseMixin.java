package com.infiniteplay.temporaldisjunction.mixin.client;

import com.infiniteplay.temporaldisjunction.*;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.Mouse;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Mouse.class)
public class MouseMixin {

    @Shadow @Final private MinecraftClient client;

    @Shadow private double y;

    @Shadow private double x;


    @Inject(at=@At(value="HEAD"), method="tick", cancellable = true)
    private void tick(CallbackInfo info) {
        if(client.player != null) {
            Vec3d pos = client.player.getEntityPos();
            DisjunctionField region = TemporalDisjunctionUnitClient.getDisjunctionFieldOfClient(pos);
            if(region != null && region.isRewind && !TemporalDisjunctionUnitClient.isPlayerImmune(client.player)) {
                info.cancel();
            }
        }

    }

}
