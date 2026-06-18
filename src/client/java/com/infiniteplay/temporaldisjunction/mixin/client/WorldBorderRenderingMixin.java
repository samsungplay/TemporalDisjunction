package com.infiniteplay.temporaldisjunction.mixin.client;

import com.infiniteplay.temporaldisjunction.TemporalDisjunctionUnitClient;
import com.infiniteplay.temporaldisjunction.DisjunctionField;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.renderer.WorldBorderRenderer;
import net.minecraft.client.renderer.state.level.WorldBorderRenderState;
import net.minecraft.world.level.border.BorderStatus;
import net.minecraft.world.level.border.WorldBorder;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(WorldBorderRenderer.class)
public class WorldBorderRenderingMixin {

    @Unique
    private ThreadLocal<WorldBorder> borderInstance = new ThreadLocal<>();

    @Inject(at = @At(value = "HEAD"), method = "extract")
    private void onUpdateRenderState(WorldBorder border, float tickProgress, Vec3 cameraPos, double viewDistanceBlocks, WorldBorderRenderState state, CallbackInfo ci) {
        borderInstance.set(border);
    }

    @Inject(at = @At(value = "RETURN"), method = "extract")
    private void onUpdateRenderStateEnd(WorldBorder border, float tickProgress, Vec3 cameraPos, double viewDistanceBlocks, WorldBorderRenderState state, CallbackInfo ci) {
        borderInstance.remove();
    }

    @ModifyExpressionValue(
            method = "extract",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/level/border/BorderStatus;getColor()I"
            )
    )
    private int modifyGetColor(int original) {

        if (borderInstance.get() == null) {
            return original;
        }

        DisjunctionField region = TemporalDisjunctionUnitClient.getDisjunctionFieldOfClientIgnoreY(new Vec3(borderInstance.get().getCenterX(), 0, borderInstance.get().getCenterZ()));

        if (region != null && region.isRewind) {

            if (borderInstance.get().getSize() < borderInstance.get().getLerpTarget()) {
                return BorderStatus.SHRINKING.getColor();
            } else if (borderInstance.get().getSize() == borderInstance.get().getLerpTarget()) {
                return BorderStatus.STATIONARY.getColor();
            } else {
                return BorderStatus.GROWING.getColor();
            }
        }

        return original;
    }


}
