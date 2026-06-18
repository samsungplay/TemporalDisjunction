package com.infiniteplay.temporaldisjunction.mixin.client;

import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerboundMovePlayerPacket.class)
public abstract class TestMixin {



    @Inject(at=@At(value= "TAIL"), method="<init>")
    private void onInit(CallbackInfo ci) {



    }


}
