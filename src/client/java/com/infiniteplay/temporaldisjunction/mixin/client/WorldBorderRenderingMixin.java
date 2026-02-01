package com.infiniteplay.temporaldisjunction.mixin.client;

import com.infiniteplay.temporaldisjunction.TemporalDisjunctionUnitClient;
import com.infiniteplay.temporaldisjunction.DisjunctionField;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.render.WorldBorderRendering;
import net.minecraft.client.render.state.WorldBorderRenderState;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.border.WorldBorder;
import net.minecraft.world.border.WorldBorderStage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(WorldBorderRendering.class)
public class WorldBorderRenderingMixin {

    @Unique
    private ThreadLocal<WorldBorder> borderInstance = new ThreadLocal<>();

    @Inject(at = @At(value = "HEAD"), method = "updateRenderState")
    private void onUpdateRenderState(WorldBorder border, float tickProgress, Vec3d cameraPos, double viewDistanceBlocks, WorldBorderRenderState state, CallbackInfo ci) {
        borderInstance.set(border);
    }

    @Inject(at = @At(value = "RETURN"), method = "updateRenderState")
    private void onUpdateRenderStateEnd(WorldBorder border, float tickProgress, Vec3d cameraPos, double viewDistanceBlocks, WorldBorderRenderState state, CallbackInfo ci) {
        borderInstance.remove();
    }

    @ModifyExpressionValue(
            method = "updateRenderState",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/border/WorldBorderStage;getColor()I"
            )
    )
    private int modifyGetColor(int original) {

        if (borderInstance.get() == null) {
            return original;
        }

        DisjunctionField region = TemporalDisjunctionUnitClient.getDisjunctionFieldOfClientIgnoreY(new Vec3d(borderInstance.get().getCenterX(), 0, borderInstance.get().getCenterZ()));

        if (region != null && region.isRewind) {

            if (borderInstance.get().getSize() < borderInstance.get().getSizeLerpTarget()) {
                return WorldBorderStage.SHRINKING.getColor();
            } else if (borderInstance.get().getSize() == borderInstance.get().getSizeLerpTarget()) {
                return WorldBorderStage.STATIONARY.getColor();
            } else {
                return WorldBorderStage.GROWING.getColor();
            }
        }

        return original;
    }


}
