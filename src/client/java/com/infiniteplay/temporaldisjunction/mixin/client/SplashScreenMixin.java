package com.infiniteplay.temporaldisjunction.mixin.client;


import com.infiniteplay.temporaldisjunction.SoundRewindManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.LoadingOverlay;
import net.minecraft.server.packs.resources.ReloadInstance;
import net.minecraft.util.ARGB;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.function.IntSupplier;

@Mixin(LoadingOverlay.class)
public class SplashScreenMixin {

    @Shadow
    @Final
    private ReloadInstance reload;

    @Shadow
    @Final
    private Minecraft minecraft;

    @Shadow
    private long fadeOutStart;

    @Shadow
    @Final
    private boolean fadeIn;
    @Shadow
    private float currentProgress;
    @Mutable
    @Shadow
    @Final
    private static IntSupplier BRAND_BACKGROUND;
    boolean first = true;
    private float soundPreloadingProgress;

    @Inject(at = @At(value = "HEAD"), method = "extractProgressBar")
    private void onRenderProgress(GuiGraphicsExtractor guiGraphicsExtractor, int minX, int minY, int maxX, int maxY, float opacity, CallbackInfo info) {
        if (SoundRewindManager.isPreloadingSounds)
            this.currentProgress = Math.min(this.soundPreloadingProgress / 100.0f, 1.0f);
    }


    @Inject(at = @At(value = "HEAD"), method = "extractRenderState")
    private void onRender(GuiGraphicsExtractor guiGraphicsExtractor, int mouseX, int mouseY, float deltaTicks, CallbackInfo info) {
        if (this.reload.isDone() && first) {

            BRAND_BACKGROUND = () -> {
                return ARGB.color(255, 0, 0, 255);
            };

            first = false;

            SoundRewindManager.rewindAllSounds(minecraft,
                    () -> {
                        this.fadeOutStart = -5;
                    },
                    (progress) -> {
                        this.soundPreloadingProgress = progress;
                    }, () -> {
                        this.fadeOutStart = -1L;
                    });

        }
    }
}
