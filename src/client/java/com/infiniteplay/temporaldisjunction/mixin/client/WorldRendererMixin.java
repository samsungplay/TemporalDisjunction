package com.infiniteplay.temporaldisjunction.mixin.client;

import com.infiniteplay.temporaldisjunction.DisjunctionField;
import com.infiniteplay.temporaldisjunction.DisjunctionFieldClient;
import com.infiniteplay.temporaldisjunction.TemporalDisjunctionMod;
import com.infiniteplay.temporaldisjunction.TemporalDisjunctionUnitClient;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.FrameGraphBuilder;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.util.math.Vec3d;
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

@Mixin(WorldRenderer.class)
public abstract class WorldRendererMixin {

    @Shadow
    @Final
    private MinecraftClient client;

    @Shadow
    private int ticks;

    @Unique
    private final ThreadLocal<Boolean> shouldLocalTick = new ThreadLocal<>();

    @Unique
    private boolean weatherTicksRewound;

    @Inject(method = "tick", at = @At(value = "HEAD"))
    private void onTickStart(Camera camera, CallbackInfo ci) {
        ClientPlayerEntity player = client.player;
        boolean shouldPlayerPosTick = player != null
                && TemporalDisjunctionUnitClient.shouldTickClient(TemporalDisjunctionMod.currentRenderK, player.getEntityPos());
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
                    target = "Lnet/minecraft/client/render/WorldRenderer;ticks:I",
                    opcode = Opcodes.PUTFIELD
            )
    )
    private boolean redirectIncrementTicks(WorldRenderer instance, int value) {
        return shouldLocalTick.get();
    }

    @Inject(method = "renderWeather", at = @At(value = "HEAD"))
    private void onRenderWeatherHead(FrameGraphBuilder frameGraphBuilder, GpuBufferSlice gpuBufferSlice, CallbackInfo ci) {
        ClientPlayerEntity player = client.player;
        if (player == null) {
            return;
        }
        DisjunctionField region = TemporalDisjunctionUnitClient.getDisjunctionFieldOfClient(player.getEntityPos());
        if (region != null && region.isRewind) {
            this.ticks = -Math.abs(this.ticks);
            this.weatherTicksRewound = true;
        }
    }

    @Inject(method = "renderWeather", at = @At(value = "RETURN"))
    private void onRenderWeatherTail(FrameGraphBuilder frameGraphBuilder, GpuBufferSlice gpuBufferSlice, CallbackInfo ci) {
        if (this.weatherTicksRewound && this.ticks < 0) {
            this.ticks = Math.abs(this.ticks);
        }
        this.weatherTicksRewound = false;
    }

    @ModifyArgs(
            method = "render",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/render/WeatherRendering;buildPrecipitationPieces(Lnet/minecraft/world/World;IFLnet/minecraft/util/math/Vec3d;Lnet/minecraft/client/render/state/WeatherRenderState;)V"
            )
    )
    private void modifyWeatherTickProgress(Args args) {
        ClientPlayerEntity player = client.player;
        if (player == null) {
            return;
        }
        DisjunctionField region = TemporalDisjunctionUnitClient.getDisjunctionFieldOfClient(player.getEntityPos());
        if (region == null) {
            return;
        }
        RenderTickCounter renderTickCounter = ((DisjunctionFieldClient) region).renderTickCounter;
        args.set(2, renderTickCounter.getTickProgress(false));
    }

    @ModifyArgs(
            method = "render",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/render/WorldBorderRendering;updateRenderState(Lnet/minecraft/world/border/WorldBorder;FLnet/minecraft/util/math/Vec3d;DLnet/minecraft/client/render/state/WorldBorderRenderState;)V"
            )
    )
    private void modifyWorldBorderTickProgress(Args args) {
        ClientPlayerEntity player = client.player;
        if (player == null) {
            return;
        }
        DisjunctionField region = TemporalDisjunctionUnitClient.getDisjunctionFieldOfClient(player.getEntityPos());
        if (region == null) {
            return;
        }
        RenderTickCounter renderTickCounter = ((DisjunctionFieldClient) region).renderTickCounter;
        args.set(1, renderTickCounter.getTickProgress(false));
    }
}
