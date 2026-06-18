package com.infiniteplay.temporaldisjunction.mixin.client;

import com.infiniteplay.temporaldisjunction.TemporalDisjunctionMod;
import com.infiniteplay.temporaldisjunction.TemporalDisjunctionModClient;
import com.infiniteplay.temporaldisjunction.TemporalDisjunctionUnitClient;
import com.infiniteplay.temporaldisjunction.ClientRewindSoundManager;
import com.infiniteplay.temporaldisjunction.packets.WriteMemoryC2SPacket;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import io.netty.buffer.Unpooled;
import net.minecraft.client.*;
import net.minecraft.client.gui.Font;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.TimerQuery;
import net.minecraft.client.gui.components.DebugScreenOverlay;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.screens.*;
import net.minecraft.client.gui.screens.inventory.*;
import net.minecraft.client.gui.screens.LevelLoadingScreen;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.multiplayer.chat.ChatListener;
import net.minecraft.client.Options;
import com.mojang.blaze3d.platform.FramerateLimitTracker;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.client.renderer.*;
import net.minecraft.client.sounds.MusicManager;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.client.gui.components.toasts.ToastManager;
import net.minecraft.client.gui.components.toasts.TutorialToast;
import net.minecraft.client.tutorial.Tutorial;
import com.mojang.blaze3d.platform.Window;
import com.mojang.blaze3d.TracyFrameCapture;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.network.Connection;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.Packet;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Util;
import net.minecraft.world.phys.HitResult;
import net.minecraft.core.BlockPos;
import net.minecraft.util.profiling.*;
import net.minecraft.util.profiling.metrics.profiling.MetricsRecorder;
import net.minecraft.util.thread.ReentrantBlockableEventLoop;
import net.minecraft.world.TickRateManager;
import org.jetbrains.annotations.Nullable;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

import java.util.Queue;
import java.util.concurrent.CompletableFuture;

@Mixin(Minecraft.class)
public abstract class MinecraftClientMixin extends ReentrantBlockableEventLoop<Runnable> {
    @Shadow
    @Final
    private Window window;


    private static int currentFps;


    @Shadow
    private @Nullable CompletableFuture<Void> pendingReload;

    public MinecraftClientMixin(String name, boolean propagatesCrashes) {
        super(name, propagatesCrashes);
    }

    @Shadow
    public abstract CompletableFuture<Void> reloadResourcePacks();

 

    @Shadow
    @Final
    private DeltaTracker.Timer deltaTracker;

    @Shadow
    public abstract void tick();

    @Shadow
    @Final
    public MouseHandler mouseHandler;

    @Shadow
    @Final
    private SoundManager soundManager;

    @Shadow
    @Final
    public GameRenderer gameRenderer;

    @Shadow
    @Final
    private RenderTarget mainRenderTarget;


    @Shadow
    private boolean pause;


    @Shadow
    @Final
    private ToastManager toastManager;


    @Shadow
    public abstract RenderTarget getMainRenderTarget();


    @Shadow
    @Nullable
    public Screen screen;

    @Shadow
    private @Nullable Overlay overlay;



    @Shadow
    @Final
    public Options options;


    @Shadow
    private int rightClickDelay;

    @Shadow
    @Nullable
    public LocalPlayer player;

    @Shadow
    @Final
    public Gui gui;

    @Shadow
    @Final
    private Tutorial tutorial;

    @Shadow
    @Nullable
    public ClientLevel level;

    @Shadow
    @Nullable
    public HitResult hitResult;

    @Shadow
    @Nullable
    public MultiPlayerGameMode gameMode;

    @Shadow
    @Final
    private TextureManager textureManager;


    @Shadow
    protected int missTime;

    @Shadow
    private void handleKeybinds() {
    }

    @Shadow
    @Final
    public LevelRenderer levelRenderer;

    @Shadow
    @Final
    private MusicManager musicManager;

    @Shadow
    @Final
    public ParticleEngine particleEngine;

    @Shadow
    private @Nullable Connection pendingConnection;

    @Shadow
    @Final
    public KeyboardHandler keyboardHandler;

    @Shadow
    private @Nullable TutorialToast socialInteractionsToast;


    @Shadow
    public abstract void setScreen(@Nullable Screen screen);


    @Shadow
    private MetricsRecorder metricsRecorder;

    @Shadow
    private double gpuUtilization;

    @Shadow
    @Nullable
    private TimerQuery.FrameProfile currentFrameProfile;



    @Shadow
    private long clientTickCount;

    @Shadow
    @Final
    private ChatListener chatListener;


    @Shadow
    public abstract DebugScreenOverlay getDebugOverlay();

    @Shadow
    @Final
    public Font font;

    @Shadow
    @Nullable
    public abstract ClientPacketListener getConnection();

    @Shadow
    private long frameTimeNs;

    @Shadow
    @Final
    @Nullable
    private TracyFrameCapture tracyFrameCapture;

    @Shadow
    @Final
    private FramerateLimitTracker framerateLimitTracker;


    @Inject(at = @At(value = "HEAD"), method = "disconnect(Lnet/minecraft/client/gui/screens/Screen;ZZ)V")
    private void onDisconnect(Screen screen, boolean bl, boolean bl2, CallbackInfo info) {
        clearClientState();
    }

    @Inject(at = @At(value = "HEAD"), method = "disconnect(Lnet/minecraft/client/gui/screens/Screen;Z)V")
    private void onDisconnect(Screen screen, boolean bl, CallbackInfo info) {
        clearClientState();
    }

    private void clearClientState() {
        TemporalDisjunctionMod.LOGGER.info("client disconnected from server");
        TemporalDisjunctionUnitClient.dimensionRegionsClientMap.clear();
        TemporalDisjunctionUnitClient.clientIndex.clear();
        TemporalDisjunctionMod.soundDurationMap.clear();
        ClientRewindSoundManager.clear();
    }
//
    @Inject(at = @At(value = "HEAD"), method = "setScreen", cancellable = true)
    private void onOpenScreen(Screen screen, CallbackInfo info) {

        if (screen == null && player != null) {

            if (this.screen instanceof SignEditScreen) {
                //TemporalDisjunctionMod.LOGGER.info("sign screen close!");
                FriendlyByteBuf packet = new FriendlyByteBuf(Unpooled.buffer());
                packet.writeUtf("sign_close");
                packet.writeUtf(player.level().dimension().identifier().toString());
                packet.writeDouble(player.position().x);
                packet.writeDouble(player.position().y);
                packet.writeDouble(player.position().z);
                packet.writeUUID(player.getUUID());
                packet.writeBlockPos(((IAbstractSignEditScreen) this.screen).getBlockEntity().getBlockPos());
                ClientPlayNetworking.send(new WriteMemoryC2SPacket(packet));
                ;
            } else {

                //TemporalDisjunctionMod.LOGGER.info("client screen close!");
                FriendlyByteBuf packet = new FriendlyByteBuf(Unpooled.buffer());
                packet.writeUtf("client_close");
                packet.writeUtf(player.level().dimension().identifier().toString());
                packet.writeDouble(player.position().x);
                packet.writeDouble(player.position().y);
                packet.writeDouble(player.position().z);
                packet.writeUUID(player.getUUID());
                if (this.screen instanceof CreativeModeInventoryScreen) {
                    packet.writeUtf("creativeinventory_screen");
                    ClientPlayNetworking.send(new WriteMemoryC2SPacket(packet));
                } else if (this.screen instanceof InventoryScreen) {
                    packet.writeUtf("inventory_screen");
                    ClientPlayNetworking.send(new WriteMemoryC2SPacket(packet));

                } else if (this.screen instanceof StructureBlockEditScreen) {
                    packet.writeUtf("structureblock_screen");
                    packet.writeBlockPos(((IStructureBlockScreen) this.screen).getStructureBlock().getBlockPos());
                    ClientPlayNetworking.send(new WriteMemoryC2SPacket(packet));
                }


            }


        } else if (player != null) {

            if ((!(screen instanceof AbstractContainerScreen) && !(screen instanceof TitleScreen) && !(screen instanceof LevelLoadingScreen)) || (screen instanceof CreativeModeInventoryScreen) || (screen instanceof InventoryScreen)) {


                FriendlyByteBuf packet = new FriendlyByteBuf(Unpooled.buffer());
                packet.writeUtf("client_open");
                packet.writeUtf(player.level().dimension().identifier().toString());
                packet.writeDouble(player.position().x);
                packet.writeDouble(player.position().y);
                packet.writeDouble(player.position().z);
                packet.writeUUID(player.getUUID());
                ClientPlayNetworking.send(new WriteMemoryC2SPacket(packet));
                ;

            }

        }

    }


    @ModifyExpressionValue(
            method = "runTick",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/DeltaTracker$Timer;advanceGameTime(J)I")
    )
    private int modifyBeginRenderTick(int original) {
        long currentTime = Util.getMillis();
        TemporalDisjunctionUnitClient.updateRenderTickerCounters(currentTime);
        TemporalDisjunctionMod.i = original;


        return original;
    }

    @ModifyExpressionValue(
            method = "runTick",
            at = @At(value = "INVOKE", target = "Ljava/lang/Math;min(II)I")
    )
    private int modifyMathMin(int original) {
        return 20;
    }


    @ModifyVariable(
            method = "runTick",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Minecraft;tick()V"),
            index = 4
    )
    private int onBeforeTick(int value) {
        TemporalDisjunctionMod.currentRenderK = value;
        return value;
    }

    ThreadLocal<Boolean> shouldLocalTick = new ThreadLocal<>();

    @Inject(
            at = @At(value = "HEAD"),
            method = "tick"
    )
    private void onTickStart(CallbackInfo ci) {
        shouldLocalTick.set(TemporalDisjunctionMod.currentRenderK < TemporalDisjunctionMod.i);
    }

    @Inject(
            at=@At(value="RETURN"),
            method= "tick"
    )
    private void onTickEnd(CallbackInfo ci) {
        shouldLocalTick.remove();
    }

    @WrapWithCondition(
            method = "tick",
            at = @At(value = "FIELD", target = "Lnet/minecraft/client/Minecraft;clientTickCount:J",
                    opcode = Opcodes.PUTFIELD)
    )
    private boolean modifyIncrementUptimeInTicks(Minecraft instance, long value) {
        return Boolean.TRUE.equals(shouldLocalTick.get());
    }

    @WrapWithCondition(
            method = "tick",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/TickRateManager;tick()V")
    )
    private boolean modifyTickManagerStep(TickRateManager instance) {
        return Boolean.TRUE.equals(shouldLocalTick.get());
    }

    @WrapWithCondition(
            method = "tick",
            at = @At(value = "FIELD", target = "Lnet/minecraft/client/Minecraft;rightClickDelay:I",
                    opcode = Opcodes.PUTFIELD)
    )
    private boolean modifyDecrementItemUseCooldown(Minecraft instance, int value) {
        return Boolean.TRUE.equals(shouldLocalTick.get());
    }

    @WrapWithCondition(
            method = "tick",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/Gui;tick(Z)V")
    )
    private boolean modifyGuiTick(Gui instance, boolean paused) {
        return Boolean.TRUE.equals(shouldLocalTick.get());
    }

    @WrapWithCondition(
            method="tick",
            at=@At(value="INVOKE", target="Lnet/minecraft/client/Minecraft;pick(F)V")
    )
    private boolean modifyPick(Minecraft instance, float tickProgress) {
        return Boolean.TRUE.equals(shouldLocalTick.get());
    }

    @WrapWithCondition(
            method="tick",
            at= @At(value = "INVOKE", target = "Lnet/minecraft/client/tutorial/Tutorial;onLookAt(Lnet/minecraft/client/multiplayer/ClientLevel;Lnet/minecraft/world/phys/HitResult;)V")
    )
    private boolean modifyTutorialTick(Tutorial instance, ClientLevel level, HitResult hitResult) {

        return Boolean.TRUE.equals(shouldLocalTick.get());
    }

    @WrapWithCondition(
            method = "tick",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/MultiPlayerGameMode;tick()V")
    )
    private boolean modifyInteractionManagerTick(MultiPlayerGameMode instance) {
        return Boolean.TRUE.equals(shouldLocalTick.get());
    }

    @WrapWithCondition(
            method = "tick",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/Screen;tick()V")
    )
    private boolean modifyScreenTick(Screen instance) {

        return Boolean.TRUE.equals(shouldLocalTick.get());
    }

    @WrapWithCondition(
            method = "tick",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/Gui;clearCache()V")
    )
    private boolean modifyResetDebugChunk(Gui instance) {
        return TemporalDisjunctionMod.currentRenderK < TemporalDisjunctionMod.i;
    }

    @WrapWithCondition(
            method = "tick",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Minecraft;handleKeybinds()V")
    )
    private boolean modifyHandleInputEvents(Minecraft instance) {
        if (this.player == null) {
            return TemporalDisjunctionMod.currentRenderK < TemporalDisjunctionMod.i;
        }
        if (TemporalDisjunctionUnitClient.isPlayerImmune(this.player)) {
            return TemporalDisjunctionMod.currentRenderK < TemporalDisjunctionMod.i;
        }
        return TemporalDisjunctionUnitClient.shouldTickClient(TemporalDisjunctionMod.currentRenderK, this.player.position());
    }

    @WrapWithCondition(
            method = "tick",
            at = @At(value = "FIELD", target = "Lnet/minecraft/client/Minecraft;missTime:I", opcode = Opcodes.PUTFIELD, ordinal = 1)
    )
    private boolean modifyDecrementAttackCooldown(Minecraft instance, int value) {
        return Boolean.TRUE.equals(shouldLocalTick.get());
    }

    @WrapWithCondition(
            method = "tick",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/GameRenderer;tick()V")
    )
    private boolean modifyGameRendererTick(GameRenderer instance) {
        return Boolean.TRUE.equals(shouldLocalTick.get());
    }



    @WrapWithCondition(
            method="tick",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/sounds/MusicManager;tick()V")
    )
    private boolean modifyMusicManagerTick(MusicManager instance) {
        return TemporalDisjunctionMod.currentRenderK < TemporalDisjunctionMod.i;
    }

    @WrapWithCondition(
            method="tick",
            at=@At(value="INVOKE", target="Lnet/minecraft/client/tutorial/Tutorial;tick()V")
    )
    private boolean modifyTutorialTick(Tutorial instance) {
        return Boolean.TRUE.equals(shouldLocalTick.get());
    }

    @WrapWithCondition(
            method = "tick",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/ClientLevel;animateTick(III)V")
    )
    private boolean modifyDoRandomDisplayTicks(ClientLevel instance, int centerX, int centerY, int centerZ) {
        return TemporalDisjunctionUnitClient.shouldTickClient(TemporalDisjunctionMod.currentRenderK, new BlockPos(centerX, centerY, centerZ));
    }

    @WrapWithCondition(
            method="tick",
            at= @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/ClientPacketListener;send(Lnet/minecraft/network/protocol/Packet;)V")
    )
    private boolean modifySendClientTickEndPacket(ClientPacketListener instance, Packet packet) {
        return Boolean.TRUE.equals(shouldLocalTick.get());
    }

    @WrapWithCondition(
            method = "tick",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/network/Connection;tick()V")
    )
    private boolean modifyClientIntegratedServerTick(Connection instance) {
        return Boolean.TRUE.equals(shouldLocalTick.get());
    }

    @Inject(
            method = "renderFrame",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/GameRenderer;update(Lnet/minecraft/client/DeltaTracker;Z)V")
    )
    private void beforeGameRendererUpdate(boolean tick, CallbackInfo ci) {
        TemporalDisjunctionMod.baseTickProgress = this.deltaTracker.getGameTimeDeltaPartialTick(false);
    }

    @ModifyArgs(
            method="renderFrame",
            at= @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/GameRenderer;update(Lnet/minecraft/client/DeltaTracker;Z)V")
    )
    private void modifyGameRendererUpdate(Args args) {
        args.set(0, getPlayerRenderDeltaTracker());
    }

    @ModifyArgs(
            method="renderFrame",
            at= @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/GameRenderer;extract(Lnet/minecraft/client/DeltaTracker;Z)V")
    )
    private void modifyGameRendererExtract(Args args) {
        args.set(0, getPlayerRenderDeltaTracker());
    }

    @Inject(
            method = "renderFrame",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/GameRenderer;render(Lnet/minecraft/client/DeltaTracker;Z)V")
    )
    private void beforeGameRendererRender(boolean tick, CallbackInfo ci) {
        TemporalDisjunctionMod.baseTickProgress = this.deltaTracker.getGameTimeDeltaPartialTick(false);
    }

    @ModifyArgs(
            method="renderFrame",
            at= @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/GameRenderer;render(Lnet/minecraft/client/DeltaTracker;Z)V")
    )
    private void modifyGameRendererRender(Args args) {
        args.set(0, getPlayerRenderDeltaTracker());
    }

    @Unique
    private DeltaTracker getPlayerRenderDeltaTracker() {
        if (player != null) {
            DeltaTracker regionDeltaTracker = TemporalDisjunctionUnitClient.getRenderTickCounterOf(player.position());
            if (TemporalDisjunctionUnitClient.isPlayerImmune(player) || regionDeltaTracker == null) {
                regionDeltaTracker = this.deltaTracker;
            }
            return regionDeltaTracker;
        }
        return this.deltaTracker;
    }

    @ModifyArgs(
            method="runTick",
            at= @At(value = "INVOKE", target = "Lnet/minecraft/client/sounds/SoundManager;pauseAllExcept([Lnet/minecraft/sounds/SoundSource;)V")
    )
    private void modifySoundManagerPauseAllExcept(Args args) {
        args.set(0, new SoundSource[]{
           SoundSource.MUSIC,
           SoundSource.UI,
           SoundSource.RECORDS
        });
    }

    @Inject(
            method = "runTick",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/DeltaTracker$Timer;updatePauseState(Z)V")
    )
    private void beforeDeltaTrackerDynamicTick(boolean tick, CallbackInfo ci) {
        TemporalDisjunctionUnitClient.tickRenderTickerCounters(this.pause);
    }


}
