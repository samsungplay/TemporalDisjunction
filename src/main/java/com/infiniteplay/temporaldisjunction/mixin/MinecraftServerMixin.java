package com.infiniteplay.temporaldisjunction.mixin;

import com.infiniteplay.temporaldisjunction.TemporalDisjunctionMod;
import com.infiniteplay.temporaldisjunction.SharedRegionClockManager;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.mojang.jtracy.DiscontinuousFrame;
import net.minecraft.network.QueryableServer;
import net.minecraft.registry.RegistryKey;
import net.minecraft.server.*;
import net.minecraft.server.command.CommandOutput;
import net.minecraft.server.function.CommandFunctionManager;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.*;
import net.minecraft.test.TestManager;
import net.minecraft.util.*;
import net.minecraft.util.crash.CrashReport;
import net.minecraft.util.math.random.Random;
import net.minecraft.util.profiler.Profiler;
import net.minecraft.util.profiler.Recorder;
import net.minecraft.util.thread.ReentrantThreadExecutor;
import net.minecraft.world.World;
import net.minecraft.world.level.storage.LevelStorage;
import net.minecraft.world.rule.GameRules;
import org.jetbrains.annotations.Nullable;
import org.objectweb.asm.Opcodes;
import org.slf4j.Logger;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.io.IOException;
import java.nio.file.Path;
import java.util.*;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

@Mixin(MinecraftServer.class)
public abstract class MinecraftServerMixin extends ReentrantThreadExecutor<ServerTask> implements CommandOutput, ChunkErrorHandler, QueryableServer {

    @Shadow
    private int ticks;

    public MinecraftServerMixin(String string) {
        super(string);
    }

    @Shadow
    protected abstract boolean setupServer() throws IOException;


    @Mutable
    @Shadow
    @Final
    private ServerMetadata metadata;


    @Shadow
    private volatile boolean running;

    @Shadow
    private @Nullable String motd;

    @Shadow
    protected abstract void tick(BooleanSupplier shouldKeepTicking);

    @Shadow
    protected abstract boolean shouldKeepTicking();

    @Shadow
    private boolean waitingForNextTick;


    @Shadow
    private volatile boolean loading;

    @Shadow
    protected abstract void setCrashReport(CrashReport report);


    @Shadow
    private boolean stopped;

    @Shadow
    protected abstract void shutdown();

    @Shadow
    protected abstract void exit();


    @Shadow
    protected abstract void tickWorlds(BooleanSupplier shouldKeepTicking);

    @Shadow
    private long lastPlayerSampleUpdate;

    @Shadow
    public abstract int getCurrentPlayerCount();

    @Shadow
    @Final
    private Random random;

    @Shadow
    private PlayerManager playerManager;

    @Shadow
    public abstract boolean save(boolean suppressLogs, boolean flush, boolean force);


    @Shadow
    public abstract CommandFunctionManager getCommandFunctionManager();

    @Shadow
    public abstract Iterable<ServerWorld> getWorlds();

    @Shadow
    @Nullable
    public abstract ServerNetworkIo getNetworkIo();

    @Shadow
    @Final
    private List<Runnable> serverGuiTickables;

    @Shadow
    public abstract PlayerManager getPlayerManager();

    @Shadow
    public abstract ServerWorld getOverworld();

    @Shadow
    protected abstract void updateMobSpawnOptions();


    @Shadow
    protected abstract void runTasksTillTickEnd();


    @Shadow
    protected abstract void endTickMetrics();

    @Shadow
    public abstract SystemDetails addSystemDetails(SystemDetails details);

    @Shadow
    @Final
    protected ApiServices apiServices;

    @Shadow
    private boolean needsDebugSetup;

    @Shadow
    @Nullable
    private MinecraftServer.DebugStart debugStart;

    @Shadow
    @Final
    private static Logger LOGGER;


    @Shadow
    private long tickStartTimeNanos;

    @Shadow
    protected abstract void sendTimeUpdatePackets(ServerWorld world);

    @Shadow
    public abstract void tickNetworkIo();

    @Shadow
    protected abstract int getPauseWhenEmptySeconds();

    @Shadow
    private int idleTickCount;

    @Shadow
    @Final
    private ServerTickManager tickManager;

    @Shadow
    protected abstract void runAutosave();

    @Shadow
    @Final
    private static long PLAYER_SAMPLE_UPDATE_INTERVAL_NANOS;

    @Shadow
    protected abstract ServerMetadata createMetadata();

    @Shadow
    private int ticksUntilAutosave;

    @Shadow
    private long recentTickTimesNanos;

    @Shadow
    @Final
    private long[] tickTimes;

    @Shadow
    private float averageTickTime;

    @Shadow
    protected abstract void pushTickLog(long tickStartTime);

    @Shadow
    private boolean hasJustExecutedTask;

    @Shadow
    private long tickEndTimeNanos;

    @Shadow
    @Final
    private static long PREPARE_START_REGION_TICK_DELAY_NANOS;

    @Shadow
    @Nullable
    private ServerMetadata.Favicon favicon;

    @Shadow
    protected abstract Optional<ServerMetadata.Favicon> loadFavicon();

    @Shadow
    public abstract boolean isPaused();

    @Shadow
    private long lastOverloadWarningNanos;

    @Shadow
    @Final
    private static long OVERLOAD_THRESHOLD_NANOS;

    @Shadow
    @Final
    private static long OVERLOAD_WARNING_INTERVAL_NANOS;

    @Shadow
    protected abstract Profiler startTickMetrics();

    @Shadow
    @Final
    private DiscontinuousFrame discontinuousFrame;

    @Shadow
    protected abstract void startTaskPerformanceLog();

    @Shadow
    protected abstract void pushPerformanceLogs();

    @Shadow
    protected abstract void pushFullTickLog();

    @Shadow
    protected static CrashReport createCrashReport(Throwable throwable) {
        return null;
    }

    @Shadow
    public abstract Path getRunDirectory();


    @Shadow
    @Final
    private Map<RegistryKey<World>, ServerWorld> worlds;

    @Shadow private Recorder recorder;

    @Shadow public abstract void forceStopRecorder();

    @Shadow private volatile boolean saving;

    @Shadow private MinecraftServer.ResourceManagerHolder resourceManagerHolder;

    @Shadow @Final protected LevelStorage.Session session;

    @Inject(at=@At(value="HEAD"), method="shutdown")
    private void onShutdownStart(CallbackInfo info) {
        TemporalDisjunctionMod.isServerClosing = true;
    }

    @Inject(at = @At(value = "RETURN"), method = "shutdown")
    private void onShutdown(CallbackInfo info) {

        TemporalDisjunctionMod.isServerClosed = true;
        SharedRegionClockManager.clear();

    }

    @WrapWithCondition(
            method = "tickWorlds",
            at = @At(value = "INVOKE", target = "Ljava/util/List;forEach(Ljava/util/function/Consumer;)V")
    )
    private boolean modifyPlayerNetworkHandlerDisableFlush(List<ServerPlayerEntity> instance, Consumer<ServerPlayerEntity> consumer) {
        return SharedRegionClockManager.getClock(1.0f).shouldRun();
    }

    @WrapWithCondition(
            method = "tickWorlds",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/server/function/CommandFunctionManager;tick()V")
    )
    private boolean modifyCommandFunctionManagerTick(CommandFunctionManager instance) {
        return SharedRegionClockManager.getClock(1.0f).shouldRun();
    }

    @WrapWithCondition(
            method = "tickWorlds",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/server/PlayerManager;updatePlayerLatency()V"))
    private boolean modifyUpdatePlayerLatency(PlayerManager instance) {
        return SharedRegionClockManager.getClock(1.0f).shouldRun();
    }

    @WrapWithCondition(
            method = "tickWorlds",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/test/TestManager;tick()V")
    )
    private boolean modifyTestManagerTick(TestManager instance) {
        return SharedRegionClockManager.getClock(1.0f).shouldRun();
    }

    @ModifyExpressionValue(
            method = "tickWorlds",
            at = @At(value = "INVOKE", target = "Ljava/util/List;iterator()Ljava/util/Iterator;", ordinal = 0)
    )
    private Iterator<Runnable> modifyServerGuiTickablesIterator(Iterator<Runnable> original) {
        if (SharedRegionClockManager.getClock(1.0f).shouldRun()) {
            return original;
        }
        return Collections.emptyIterator();
    }

    @ModifyExpressionValue(
            method = "tickWorlds",
            at = @At(value = "INVOKE", target = "Ljava/util/List;iterator()Ljava/util/Iterator;", ordinal = 1)
    )
    private Iterator<ServerPlayerEntity> modifyPlayerListIterator(Iterator<ServerPlayerEntity> original) {
        if (SharedRegionClockManager.getClock(1.0f).shouldRun()) {
            return original;
        }
        return Collections.emptyIterator();
    }

    @Inject(at=@At(value="HEAD"), method="tick")
    private void onTickStart(BooleanSupplier shouldKeepTicking, CallbackInfo ci) {
        SharedRegionClockManager.tickAll();
    }

    @WrapWithCondition(
            method = "tick",
            at = @At(value = "FIELD", target = "Lnet/minecraft/server/MinecraftServer;idleTickCount:I", opcode = Opcodes.PUTFIELD)
    )
    private boolean modifyIncrementIdleTickCount(MinecraftServer instance, int value) {
        return SharedRegionClockManager.getClock(1.0f).shouldRun();
    }

    @WrapWithCondition(
            method = "tick",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/server/MinecraftServer;runAutosave()V")
    )
    private boolean modifyRunAutoSave(MinecraftServer instance) {
        return SharedRegionClockManager.getClock(1.0f).shouldRun();
    }

    @WrapWithCondition(
            method = "tick",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/server/MinecraftServer;tickNetworkIo()V")
    )
    private boolean modifyTickNetworkIO(MinecraftServer instance) {
        return true;
    }

    @WrapWithCondition(
            method = "tick",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/server/ServerTickManager;step()V")
    )
    private boolean modifyTickManagerStep(ServerTickManager instance) {
        return SharedRegionClockManager.getClock(1.0f).shouldRun();
    }

    @WrapWithCondition(
            method="tick",
            at= @At(value = "FIELD", target = "Lnet/minecraft/server/MinecraftServer;ticksUntilAutosave:I", opcode = Opcodes.PUTFIELD)
    )
    private boolean modifyDecrementTicksUntilAutosave(MinecraftServer instance, int value) {
        return SharedRegionClockManager.getClock(1.0f).shouldRun();
    }

    @Unique
    private boolean firstTick = true;

    @Unique
    public void recordTickDuration(long startTimeNs) {
        long durationNs = Util.getMeasuringTimeNano() - startTimeNs;

        if (firstTick) {
            SharedRegionClockManager.averageTickDuration = durationNs;
            firstTick = false;
        } else {
            double alpha = 0.1; // smoothing factor (lower = smoother)
            SharedRegionClockManager.averageTickDuration = (1 - alpha) * SharedRegionClockManager.averageTickDuration + alpha * durationNs;
        }
    }

    @Inject(at = @At(value = "HEAD"), method = "runServer")
    private void onRunServerStart(CallbackInfo info) {
        TemporalDisjunctionMod.instance.serverInstance = this.playerManager.getServer();
    }

    @Unique
    private ThreadLocal<Long> tickStartTime = new ThreadLocal<>();

    @Inject(
            method = "runServer",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/server/MinecraftServer;isPaused()Z")
    )
    private void beforeIsPausedCall(CallbackInfo ci) {
        tickStartTime.set(Util.getMeasuringTimeNano());
    }

    @ModifyExpressionValue(
            method="runServer",
            at= @At(value = "INVOKE", target = "Lnet/minecraft/server/ServerTickManager;getNanosPerTick()J")
    )
    private long modifyGetNanosPerTick(long original) {
        return TemporalDisjunctionMod.MAX_NANOSECONDS_PER_TICK;
    }

    @Inject(
            method="runServer",
            at= @At(value = "INVOKE", target = "Lnet/minecraft/server/MinecraftServer;pushPerformanceLogs()V")
    )
    private void afterRunTasksTillTickEnd(CallbackInfo ci) {
        recordTickDuration(tickStartTime.get());
        tickStartTime.remove();
    }

}
