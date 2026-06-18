package com.infiniteplay.temporaldisjunction.mixin.client;

import com.infiniteplay.temporaldisjunction.TemporalDisjunctionMod;
import com.infiniteplay.temporaldisjunction.TemporalDisjunctionModClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.TransferState;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ConnectScreen.class)
public class ConnectScreenMixin {
    @Inject(at=@At(value="HEAD"),method="startConnecting")
    private static void onConnect(Screen parent, Minecraft minecraft, ServerAddress serverAddress, ServerData serverData, boolean quickPlay, TransferState transferState, CallbackInfo ci) {
        TemporalDisjunctionMod.LOGGER.info("singleton ip saved : " + serverAddress.getHost() + ":" + serverAddress.getPort());
        TemporalDisjunctionModClient.currentServerAddress = serverAddress.getHost();
    }
}
