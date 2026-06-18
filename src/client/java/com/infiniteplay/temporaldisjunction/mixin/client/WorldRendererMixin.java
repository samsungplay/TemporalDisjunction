package com.infiniteplay.temporaldisjunction.mixin.client;

import com.infiniteplay.temporaldisjunction.DisjunctionField;
import com.infiniteplay.temporaldisjunction.DisjunctionFieldClient;
import com.infiniteplay.temporaldisjunction.TemporalDisjunctionMod;
import com.infiniteplay.temporaldisjunction.TemporalDisjunctionUnitClient;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.framegraph.FrameGraphBuilder;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.LevelRenderer;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

@Mixin(LevelRenderer.class)
public abstract class WorldRendererMixin {

    @Shadow
    @Final
    private Minecraft minecraft;

    @Shadow
    private int ticks;

    @Unique
    private final ThreadLocal<Boolean> shouldLocalTick = new ThreadLocal<>();

    @Unique
    private boolean weatherTicksRewound;

    @Inject(method = "tick", at = @At(value = "HEAD"))
    private void onTickStart(Camera camera, CallbackInfo ci) {
        LocalPlayer player = minecraft.player;
        boolean shouldPlayerPosTick = player != null
                && TemporalDisjunctionUnitClient.shouldTickClient(TemporalDisjunctionMod.currentRenderK, player.position());
        boolean isPlayerImmune = player != null
                && TemporalDisjunctionUnitClient.isPlayerImmune(player)
                && TemporalDisjunctionMod.currentRenderK < TemporalDisjunctionMod.i;
        shouldLocalTick.set(shouldPlayerPosTick
                || isPlayerImmune
                || (player == null && TemporalDisjunctionMod.currentRenderK < TemporalDisjunctionMod.i));
    }

    @Inject(method = "tick", at = @At(value = "RETURN"))
    private void onTickEnd(Camera camera, CallbackInfo ci) {
        shouldLocalTick.remove();
    }

    @WrapWithCondition(
            method = "tick",
            at = @At(
                    value = "FIELD",
                    target = "Lnet/minecraft/client/renderer/LevelRenderer;ticks:I",
                    opcode = Opcodes.PUTFIELD
            )
    )
    private boolean redirectIncrementTicks(LevelRenderer instance, int value) {
        return shouldLocalTick.get();
    }

    @Inject(method = "addWeatherPass", at = @At(value = "HEAD"))
    private void onRenderWeatherHead(FrameGraphBuilder frameGraphBuilder, GpuBufferSlice gpuBufferSlice, CallbackInfo ci) {
        LocalPlayer player = minecraft.player;
        if (player == null) {
            return;
        }
        DisjunctionField region = TemporalDisjunctionUnitClient.getDisjunctionFieldOfClient(player.position());
        if (region != null && region.isRewind) {
            this.ticks = -Math.abs(this.ticks);
            this.weatherTicksRewound = true;
        }
    }

    @Inject(method = "addWeatherPass", at = @At(value = "RETURN"))
    private void onRenderWeatherTail(FrameGraphBuilder frameGraphBuilder, GpuBufferSlice gpuBufferSlice, CallbackInfo ci) {
        if (this.weatherTicksRewound && this.ticks < 0) {
            this.ticks = Math.abs(this.ticks);
        }
        this.weatherTicksRewound = false;
    }

    @ModifyArgs(
            method = "extractLevel",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/renderer/WeatherEffectRenderer;extractRenderState(Lnet/minecraft/world/level/Level;IFLnet/minecraft/world/phys/Vec3;Lnet/minecraft/client/renderer/state/level/WeatherRenderState;)V"
            )
    )
    private void modifyWeatherTickProgress(Args args) {
        LocalPlayer player = minecraft.player;
        if (player == null) {
            return;
        }
        DisjunctionField region = TemporalDisjunctionUnitClient.getDisjunctionFieldOfClient(player.position());
        if (region == null) {
            return;
        }
        DeltaTracker renderTickCounter = ((DisjunctionFieldClient) region).renderTickCounter;
        args.set(2, renderTickCounter.getGameTimeDeltaPartialTick(false));
    }

    @ModifyArgs(
            method = "extractLevel",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/renderer/WorldBorderRenderer;extract(Lnet/minecraft/world/level/border/WorldBorder;FLnet/minecraft/world/phys/Vec3;DLnet/minecraft/client/renderer/state/level/WorldBorderRenderState;)V"
            )
    )
    private void modifyWorldBorderTickProgress(Args args) {
        LocalPlayer player = minecraft.player;
        if (player == null) {
            return;
        }
        DisjunctionField region = TemporalDisjunctionUnitClient.getDisjunctionFieldOfClient(player.position());
        if (region == null) {
            return;
        }
        DeltaTracker renderTickCounter = ((DisjunctionFieldClient) region).renderTickCounter;
        args.set(1, renderTickCounter.getGameTimeDeltaPartialTick(false));
    }
}
