package com.infiniteplay.temporaldisjunction.mixin;

import com.infiniteplay.temporaldisjunction.WorldBorderMemoryTracker;
import net.minecraft.world.level.border.WorldBorder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(WorldBorder.class)
public abstract class WorldBorderMixin {

    @Inject(method = "setCenter", at = @At("HEAD"))
    private void temporaldisjunction$rememberSetCenter(double x, double z, CallbackInfo ci) {
        WorldBorder worldBorder = (WorldBorder) (Object) this;
        WorldBorderMemoryTracker.rememberSetCenter(worldBorder, worldBorder.getCenterX(), worldBorder.getCenterZ());
    }

    @Inject(method = "setSize", at = @At("HEAD"))
    private void temporaldisjunction$rememberSetSize(double size, CallbackInfo ci) {
        WorldBorder worldBorder = (WorldBorder) (Object) this;
        WorldBorderMemoryTracker.rememberSetSize(worldBorder, worldBorder.getSize());
    }

    @Inject(method = "lerpSizeBetween", at = @At("HEAD"))
    private void temporaldisjunction$rememberLerpSize(double fromSize, double toSize, long lerpTime, long currentTime, CallbackInfo ci) {
        WorldBorder worldBorder = (WorldBorder) (Object) this;
        WorldBorderMemoryTracker.rememberLerpSize(worldBorder, fromSize, toSize, lerpTime);
    }

    @Inject(method = "setWarningTime", at = @At("HEAD"))
    private void temporaldisjunction$rememberSetWarningTime(int warningTime, CallbackInfo ci) {
        WorldBorder worldBorder = (WorldBorder) (Object) this;
        WorldBorderMemoryTracker.rememberSetWarningTime(worldBorder, worldBorder.getWarningTime());
    }

    @Inject(method = "setWarningBlocks", at = @At("HEAD"))
    private void temporaldisjunction$rememberSetWarningBlocks(int warningBlocks, CallbackInfo ci) {
        WorldBorder worldBorder = (WorldBorder) (Object) this;
        WorldBorderMemoryTracker.rememberSetWarningBlocks(worldBorder, worldBorder.getWarningBlocks());
    }
}
