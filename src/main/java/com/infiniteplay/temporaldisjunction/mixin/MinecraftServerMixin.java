package com.infiniteplay.temporaldisjunction.mixin;

import com.infiniteplay.temporaldisjunction.SharedRegionClockManager;
import com.infiniteplay.temporaldisjunction.TemporalDisjunctionMod;
import com.infiniteplay.temporaldisjunction.RegionClockManager;
import com.infiniteplay.temporaldisjunction.DisjunctionField;
import com.infiniteplay.temporaldisjunction.sound.ServerSoundSessionTimeline;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import net.minecraft.gametest.framework.GameTestTicker;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.ServerFunctionManager;
import net.minecraft.server.ServerTickRateManager;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Util;
import net.minecraft.world.clock.ServerClockManager;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Collections;
import java.util.Iterator;
import java.util.function.BooleanSupplier;

@Mixin(MinecraftServer.class)
public abstract class MinecraftServerMixin {
    @Unique
    private boolean temporaldisjunction$firstTick = true;

    @Unique
    private final ThreadLocal<Long> temporaldisjunction$tickStartTime = new ThreadLocal<>();

    @Unique
    private boolean temporaldisjunction$shouldRunNormalServerClock() {
        return SharedRegionClockManager.getClock(1.0f).shouldRun();
    }

    @Inject(method = "stopServer", at = @At("HEAD"))
    private void temporaldisjunction$onStopServerStart(CallbackInfo ci) {
        TemporalDisjunctionMod.isServerClosing = true;
    }

    @Inject(method = "stopServer", at = @At("RETURN"))
    private void temporaldisjunction$onStopServer(CallbackInfo ci) {
        TemporalDisjunctionMod.isServerClosed = true;
        SharedRegionClockManager.clear();
    }

    @Inject(method = "tickServer", at = @At("HEAD"))
    private void temporaldisjunction$onTickServerStart(BooleanSupplier shouldKeepTicking, CallbackInfo ci) {
        SharedRegionClockManager.tickAll();
        MinecraftServer server = (MinecraftServer) (Object) this;
        RegionClockManager.tick(server);
        ServerSoundSessionTimeline.tick(server);
        if (SharedRegionClockManager.getClock(1.0f).tryConsume("REGION_CLOCK_SYNC", 1_000_000_000L)) {
            RegionClockManager.sync(server);
        }
    }

    @Inject(method = "setWeatherParameters", at = @At("HEAD"))
    private void temporaldisjunction$rememberGlobalWeatherCommand(
            int clearWeatherTime,
            int rainTime,
            boolean raining,
            boolean thundering,
            CallbackInfo ci
    ) {
        MinecraftServer server = (MinecraftServer) (Object) this;
        for (ServerLevel level : server.getAllLevels()) {
            DisjunctionField.rememberGlobalWeather(level);
        }
    }

    @WrapWithCondition(
            method = "tickChildren",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/clock/ServerClockManager;tick()V")
    )
    private boolean temporaldisjunction$modifyServerClockManagerTick(ServerClockManager instance) {
        return temporaldisjunction$shouldRunNormalServerClock();
    }

    @WrapWithCondition(
            method = "tickServer",
            at = @At(value = "FIELD", target = "Lnet/minecraft/server/MinecraftServer;emptyTicks:I", opcode = Opcodes.PUTFIELD)
    )
    private boolean temporaldisjunction$modifyEmptyTicks(MinecraftServer instance, int value) {
        return temporaldisjunction$shouldRunNormalServerClock();
    }

    @WrapWithCondition(
            method = "tickServer",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/server/ServerTickRateManager;tick()V")
    )
    private boolean temporaldisjunction$modifyTickRateManagerTick(ServerTickRateManager instance) {
        return temporaldisjunction$shouldRunNormalServerClock();
    }

    @WrapWithCondition(
            method = "tickServer",
            at = @At(value = "FIELD", target = "Lnet/minecraft/server/MinecraftServer;ticksUntilAutosave:I", opcode = Opcodes.PUTFIELD)
    )
    private boolean temporaldisjunction$modifyTicksUntilAutosave(MinecraftServer instance, int value) {
        return temporaldisjunction$shouldRunNormalServerClock();
    }

    @WrapWithCondition(
            method = "tickServer",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/server/MinecraftServer;autoSave()V")
    )
    private boolean temporaldisjunction$modifyAutoSave(MinecraftServer instance) {
        return temporaldisjunction$shouldRunNormalServerClock();
    }

    @WrapWithCondition(
            method = "tickChildren",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/server/ServerFunctionManager;tick()V")
    )
    private boolean temporaldisjunction$modifyServerFunctionManagerTick(ServerFunctionManager instance) {
        return temporaldisjunction$shouldRunNormalServerClock();
    }

    @WrapWithCondition(
            method = "tickChildren",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/gametest/framework/GameTestTicker;tick()V")
    )
    private boolean temporaldisjunction$modifyGameTestTicker(GameTestTicker instance) {
        return temporaldisjunction$shouldRunNormalServerClock();
    }

    @ModifyExpressionValue(
            method = "tickChildren",
            at = @At(value = "INVOKE", target = "Ljava/util/List;iterator()Ljava/util/Iterator;", ordinal = 0)
    )
    private Iterator<Runnable> temporaldisjunction$modifyServerGuiTickablesIterator(Iterator<Runnable> original) {
        if (temporaldisjunction$shouldRunNormalServerClock()) {
            return original;
        }
        return Collections.emptyIterator();
    }

    @Inject(
            method = "runServer",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/server/MinecraftServer;isPaused()Z")
    )
    private void temporaldisjunction$beforeIsPausedCall(CallbackInfo ci) {
        temporaldisjunction$tickStartTime.set(Util.getNanos());
    }

    @ModifyExpressionValue(
            method = "runServer",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/server/ServerTickRateManager;nanosecondsPerTick()J")
    )
    private long temporaldisjunction$modifyNanosecondsPerTick(long original) {
        return TemporalDisjunctionMod.MAX_NANOSECONDS_PER_TICK;
    }

    @Inject(
            method = "runServer",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/server/MinecraftServer;logFullTickTime()V")
    )
    private void temporaldisjunction$beforeLogFullTickTime(CallbackInfo ci) {
        Long startTimeNs = temporaldisjunction$tickStartTime.get();
        if (startTimeNs != null) {
            temporaldisjunction$recordTickDuration(startTimeNs);
            temporaldisjunction$tickStartTime.remove();
        }
    }

    @Unique
    private void temporaldisjunction$recordTickDuration(long startTimeNs) {
        long durationNs = Util.getNanos() - startTimeNs;

        if (temporaldisjunction$firstTick) {
            SharedRegionClockManager.averageTickDuration = durationNs;
            temporaldisjunction$firstTick = false;
        } else {
            double alpha = 0.1;
            SharedRegionClockManager.averageTickDuration =
                    (1 - alpha) * SharedRegionClockManager.averageTickDuration + alpha * durationNs;
        }
    }
}
