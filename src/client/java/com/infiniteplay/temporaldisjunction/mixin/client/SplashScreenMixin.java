package com.infiniteplay.temporaldisjunction.mixin.client;


import com.infiniteplay.temporaldisjunction.SoundRewindManager;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.SplashOverlay;
import net.minecraft.resource.ResourceReload;
import net.minecraft.util.math.ColorHelper;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.function.IntSupplier;

@Mixin(SplashOverlay.class)
public class SplashScreenMixin {

    @Shadow
    @Final
    private ResourceReload reload;

    @Shadow
    @Final
    private MinecraftClient client;

    @Shadow
    private long reloadCompleteTime;

    @Shadow
    @Final
    private boolean reloading;

    @Shadow
    private float progress;
    @Mutable
    @Shadow
    @Final
    private static IntSupplier BRAND_ARGB;
    boolean first = true;
    private float soundPreloadingProgress;

    @Inject(at = @At(value = "HEAD"), method = "renderProgressBar")
    private void onRenderProgress(CallbackInfo info) {
        if (SoundRewindManager.isPreloadingSounds)
            this.progress = soundPreloadingProgress / 100.0f;
    }


    @Inject(at = @At(value = "HEAD"), method = "render")
    private void onRender(DrawContext context, int mouseX, int mouseY, float deltaTicks, CallbackInfo info) {
        if (this.reload.isComplete() && first) {

            BRAND_ARGB = () -> {
                return ColorHelper.getArgb(255, 0, 0, 255);
            };

            first = false;

            SoundRewindManager.rewindAllSounds(client,
                    () -> {
                        this.reloadCompleteTime = -5;
                    },
                    (progress) -> {
                        this.soundPreloadingProgress = progress;
                    }, () -> {
                        this.reloadCompleteTime = -1L;
                    });

        }
    }
}
