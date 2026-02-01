package com.infiniteplay.temporaldisjunction.mixin.client;

import com.infiniteplay.temporaldisjunction.TemporalDisjunctionMod;
import com.infiniteplay.temporaldisjunction.TemporalDisjunctionModClient;
import com.infiniteplay.temporaldisjunction.TemporalDisjunctionUnitClient;
import com.infiniteplay.temporaldisjunction.packets.WriteMemoryC2SPacket;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.client.*;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gl.GlTimer;
import net.minecraft.client.gui.hud.DebugHud;
import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.client.gui.screen.*;
import net.minecraft.client.gui.screen.ingame.*;
import net.minecraft.client.gui.screen.world.LevelLoadingScreen;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.network.ClientPlayerInteractionManager;
import net.minecraft.client.network.message.MessageHandler;
import net.minecraft.client.option.GameOptions;
import net.minecraft.client.option.InactivityFpsLimiter;
import net.minecraft.client.particle.ParticleManager;
import net.minecraft.client.render.*;
import net.minecraft.client.sound.MusicTracker;
import net.minecraft.client.sound.SoundManager;
import net.minecraft.client.texture.TextureManager;
import net.minecraft.client.toast.ToastManager;
import net.minecraft.client.toast.TutorialToast;
import net.minecraft.client.tutorial.TutorialManager;
import net.minecraft.client.util.Window;
import net.minecraft.client.util.tracy.TracyFrameCapturer;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.network.ClientConnection;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.network.packet.Packet;
import net.minecraft.server.integrated.IntegratedServer;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.Util;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.profiler.*;
import net.minecraft.util.thread.ReentrantThreadExecutor;
import net.minecraft.world.tick.TickManager;
import org.jetbrains.annotations.Nullable;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

import java.util.Queue;
import java.util.concurrent.CompletableFuture;

@Mixin(MinecraftClient.class)
public abstract class MinecraftClientMixin extends ReentrantThreadExecutor<Runnable> {
    @Shadow
    @Final
    private Window window;

    public MinecraftClientMixin(String string) {
        super(string);
    }

    private static int currentFps;

    @Shadow
    public abstract void scheduleStop();

    @Shadow
    private @Nullable CompletableFuture<Void> resourceReloadFuture;

    @Shadow
    public abstract CompletableFuture<Void> reloadResources();

 

    @Shadow
    @Final
    private RenderTickCounter.Dynamic renderTickCounter;

    @Shadow
    public abstract void tick();

    @Shadow
    @Final
    public Mouse mouse;

    @Shadow
    @Final
    private SoundManager soundManager;

    @Shadow
    @Final
    public GameRenderer gameRenderer;

    @Shadow
    @Final
    private Framebuffer framebuffer;

    @Shadow
    public boolean skipGameRender;

    @Shadow
    private boolean paused;


    @Shadow
    @Final
    private ToastManager toastManager;


    @Shadow
    public abstract Framebuffer getFramebuffer();


    @Shadow
    private int fpsCounter;

    @Shadow
    public abstract boolean isIntegratedServerRunning();

    @Shadow
    @Nullable
    public Screen currentScreen;

    @Shadow
    private @Nullable Overlay overlay;

    @Shadow
    private @Nullable IntegratedServer server;


    @Shadow
    private long lastMetricsSampleTime;

    @Shadow
    private long nextDebugInfoUpdateTime;



    @Shadow
    @Final
    public GameOptions options;


    @Shadow
    protected abstract void render(boolean tick);

    @Shadow
    private int itemUseCooldown;

    @Shadow
    @Nullable
    public ClientPlayerEntity player;

    @Shadow
    @Final
    public InGameHud inGameHud;

    @Shadow
    @Final
    private TutorialManager tutorialManager;

    @Shadow
    @Nullable
    public ClientWorld world;

    @Shadow
    @Nullable
    public HitResult crosshairTarget;

    @Shadow
    @Nullable
    public ClientPlayerInteractionManager interactionManager;

    @Shadow
    @Final
    private TextureManager textureManager;


    @Shadow
    protected int attackCooldown;

    @Shadow
    protected abstract void handleInputEvents();

    @Shadow
    @Final
    public WorldRenderer worldRenderer;

    @Shadow
    @Final
    private MusicTracker musicTracker;

    @Shadow
    @Final
    public ParticleManager particleManager;

    @Shadow
    private @Nullable ClientConnection integratedServerConnection;

    @Shadow
    @Final
    public Keyboard keyboard;


    @Shadow
    protected abstract boolean isConnectedToServer();

    @Shadow
    private @Nullable TutorialToast socialInteractionsToast;


    @Shadow
    public abstract void setScreen(@Nullable Screen screen);


    @Shadow
    private Recorder recorder;

    @Shadow
    private double gpuUtilizationPercentage;

    @Shadow
    @Nullable
    private GlTimer.Query currentGlTimerQuery;

    @Shadow
    private long metricsSampleDuration;

    @Shadow
    private long uptimeInTicks;

    @Shadow
    @Final
    private MessageHandler messageHandler;


    @Shadow
    public abstract DebugHud getDebugHud();

    @Shadow
    @Final
    public TextRenderer textRenderer;

    @Shadow
    @Nullable
    public abstract ClientPlayNetworkHandler getNetworkHandler();

    @Shadow
    private long renderTime;

    @Shadow
    @Final
    @Nullable
    private TracyFrameCapturer tracyFrameCapturer;

    @Shadow
    @Final
    private InactivityFpsLimiter inactivityFpsLimiter;


    @Inject(at = @At(value = "HEAD"), method = "disconnect(Lnet/minecraft/client/gui/screen/Screen;ZZ)V")
    private void onDisconnect(Screen screen, boolean bl, boolean bl2, CallbackInfo info) {
        clearClientState();
    }

    @Inject(at = @At(value = "HEAD"), method = "disconnect(Lnet/minecraft/client/gui/screen/Screen;Z)V")
    private void onDisconnect(Screen screen, boolean bl, CallbackInfo info) {
        clearClientState();
    }

    private void clearClientState() {
        TemporalDisjunctionMod.LOGGER.info("client disconnected from server");
        TemporalDisjunctionUnitClient.dimensionRegionsClientMap.clear();
        TemporalDisjunctionUnitClient.clientIndex.clear();
        TemporalDisjunctionMod.soundDurationMap.clear();
        TemporalDisjunctionModClient.soundRewindPointsMap.clear();
        TemporalDisjunctionModClient.soundSeekMap.clear();
        TemporalDisjunctionModClient.soundForwardPointsMap.clear();
        TemporalDisjunctionModClient.loopingSoundPrevIsRewindMap.clear();
    }
//
    @Inject(at = @At(value = "HEAD"), method = "setScreen", cancellable = true)
    private void onOpenScreen(Screen screen, CallbackInfo info) {

        if (screen == null && player != null) {

            if (this.currentScreen instanceof SignEditScreen) {
                //TemporalDisjunctionMod.LOGGER.info("sign screen close!");
                PacketByteBuf packet = PacketByteBufs.create();
                packet.writeString("sign_close");
                packet.writeString(player.getEntityWorld().getRegistryKey().getValue().toString());
                packet.writeDouble(player.getEntityPos().x);
                packet.writeDouble(player.getEntityPos().y);
                packet.writeDouble(player.getEntityPos().z);
                packet.writeUuid(player.getUuid());
                packet.writeBlockPos(((IAbstractSignEditScreen) currentScreen).getBlockEntity().getPos());
                ClientPlayNetworking.send(new WriteMemoryC2SPacket(packet));
                ;
            } else {

                //TemporalDisjunctionMod.LOGGER.info("client screen close!");
                PacketByteBuf packet = PacketByteBufs.create();
                packet.writeString("client_close");
                packet.writeString(player.getEntityWorld().getRegistryKey().getValue().toString());
                packet.writeDouble(player.getEntityPos().x);
                packet.writeDouble(player.getEntityPos().y);
                packet.writeDouble(player.getEntityPos().z);
                packet.writeUuid(player.getUuid());
                if (currentScreen instanceof CreativeInventoryScreen) {
                    packet.writeString("creativeinventory_screen");
                    ClientPlayNetworking.send(new WriteMemoryC2SPacket(packet));
                } else if (currentScreen instanceof InventoryScreen) {
                    packet.writeString("inventory_screen");
                    ClientPlayNetworking.send(new WriteMemoryC2SPacket(packet));

                } else if (currentScreen instanceof StructureBlockScreen) {
                    packet.writeString("structureblock_screen");
                    packet.writeBlockPos(((IStructureBlockScreen) currentScreen).getStructureBlock().getPos());
                    ClientPlayNetworking.send(new WriteMemoryC2SPacket(packet));
                }


            }


        } else if (player != null) {

            if ((!(screen instanceof HandledScreen) && !(screen instanceof TitleScreen) && !(screen instanceof LevelLoadingScreen)) || (screen instanceof CreativeInventoryScreen) || (screen instanceof InventoryScreen)) {


                PacketByteBuf packet = PacketByteBufs.create();
                packet.writeString("client_open");
                packet.writeString(player.getEntityWorld().getRegistryKey().getValue().toString());
                packet.writeDouble(player.getEntityPos().x);
                packet.writeDouble(player.getEntityPos().y);
                packet.writeDouble(player.getEntityPos().z);
                packet.writeUuid(player.getUuid());
                ClientPlayNetworking.send(new WriteMemoryC2SPacket(packet));
                ;

            }

        }

    }


    @ModifyExpressionValue(
            method = "render",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/RenderTickCounter$Dynamic;beginRenderTick(JZ)I")
    )
    private int modifyBeginRenderTick(int original) {
        long currentTime = Util.getMeasuringTimeMs();
        TemporalDisjunctionUnitClient.updateRenderTickerCounters(currentTime);
        TemporalDisjunctionMod.i = original;


        return original;
    }

    @ModifyExpressionValue(
            method = "render",
            at = @At(value = "INVOKE", target = "Ljava/lang/Math;min(II)I")
    )
    private int modifyMathMin(int original) {
        return 20;
    }


    @ModifyVariable(
            method = "render",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/MinecraftClient;tick()V"),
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
        boolean shouldPlayerPosTick = (player != null && TemporalDisjunctionUnitClient.shouldTickClient(TemporalDisjunctionMod.currentRenderK, player.getEntityPos()));
        boolean isPlayerImmune = (player != null && TemporalDisjunctionUnitClient.isPlayerImmune(player) && TemporalDisjunctionMod.currentRenderK < TemporalDisjunctionMod.i);
        shouldLocalTick.set(shouldPlayerPosTick || isPlayerImmune || (player == null && TemporalDisjunctionMod.currentRenderK < TemporalDisjunctionMod.i));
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
            at = @At(value = "FIELD", target = "Lnet/minecraft/client/MinecraftClient;uptimeInTicks:J",
                    opcode = Opcodes.PUTFIELD)
    )
    private boolean modifyIncrementUptimeInTicks(MinecraftClient instance, long value) {
        return shouldLocalTick.get();
    }

    @WrapWithCondition(
            method = "tick",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/tick/TickManager;step()V")
    )
    private boolean modifyTickManagerStep(TickManager instance) {
        return shouldLocalTick.get();
    }

    @WrapWithCondition(
            method = "tick",
            at = @At(value = "FIELD", target = "Lnet/minecraft/client/MinecraftClient;itemUseCooldown:I",
                    opcode = Opcodes.PUTFIELD)
    )
    private boolean modifyDecrementItemUseCooldown(MinecraftClient instance, int value) {
        return shouldLocalTick.get();
    }

    @WrapWithCondition(
            method = "tick",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/hud/InGameHud;tick(Z)V")
    )
    private boolean modifyInGameHudTick(InGameHud instance, boolean paused) {
        return shouldLocalTick.get();
    }

    @WrapWithCondition(
            method="tick",
            at=@At(value="INVOKE", target="Lnet/minecraft/client/render/GameRenderer;updateCrosshairTarget(F)V")
    )
    private boolean modifyUpdateCrosshairTarget(GameRenderer instance, float tickProgress) {
        return shouldLocalTick.get();
    }

    @WrapWithCondition(
            method="tick",
            at= @At(value = "INVOKE", target = "Lnet/minecraft/client/tutorial/TutorialManager;tick(Lnet/minecraft/client/world/ClientWorld;Lnet/minecraft/util/hit/HitResult;)V")
    )
    private boolean modifyTutorialManagerTick(TutorialManager instance, ClientWorld world, HitResult hitResult) {

        return shouldLocalTick.get();
    }

    @WrapWithCondition(
            method = "tick",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/network/ClientPlayerInteractionManager;tick()V")
    )
    private boolean modifyInteractionManagerTick(ClientPlayerInteractionManager instance) {
        return shouldLocalTick.get();
    }

    @WrapWithCondition(
            method = "tick",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screen/Screen;tick()V")
    )
    private boolean modifyScreenTick(Screen instance) {

        return shouldLocalTick.get();
    }

    @WrapWithCondition(
            method = "tick",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/hud/InGameHud;resetDebugHudChunk()V")
    )
    private boolean modifyResetDebugChunk(InGameHud instance) {
        return TemporalDisjunctionMod.currentRenderK < TemporalDisjunctionMod.i;
    }

    @WrapWithCondition(
            method = "tick",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/MinecraftClient;handleInputEvents()V")
    )
    private boolean modifyHandleInputEvents(MinecraftClient instance) {
        return TemporalDisjunctionMod.currentRenderK < TemporalDisjunctionMod.i;
    }

    @WrapWithCondition(
            method = "tick",
            at = @At(value = "FIELD", target = "Lnet/minecraft/client/MinecraftClient;attackCooldown:I", opcode = Opcodes.PUTFIELD, ordinal = 1)
    )
    private boolean modifyDecrementAttackCooldown(MinecraftClient instance, int value) {
        return shouldLocalTick.get();
    }

    @WrapWithCondition(
            method = "tick",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/GameRenderer;tick()V")
    )
    private boolean modifyGameRendererTick(GameRenderer instance) {
        return shouldLocalTick.get();
    }



    @WrapWithCondition(
            method="tick",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/sound/MusicTracker;tick()V")
    )
    private boolean modifyMusicTrackerTick(MusicTracker instance) {
        return TemporalDisjunctionMod.currentRenderK < TemporalDisjunctionMod.i;
    }

    @WrapWithCondition(
            method="tick",
            at=@At(value="INVOKE", target="Lnet/minecraft/client/tutorial/TutorialManager;tick()V")
    )
    private boolean modifyTutorialManagerTick(TutorialManager instance) {
        return shouldLocalTick.get();
    }

    @WrapWithCondition(
            method = "tick",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/world/ClientWorld;doRandomBlockDisplayTicks(III)V")
    )
    private boolean modifyDoRandomDisplayTicks(ClientWorld instance, int centerX, int centerY, int centerZ) {
        return TemporalDisjunctionUnitClient.shouldTickClient(TemporalDisjunctionMod.currentRenderK, new BlockPos(centerX, centerY, centerZ));
    }

    @WrapWithCondition(
            method="tick",
            at= @At(value = "INVOKE", target = "Lnet/minecraft/client/network/ClientPlayNetworkHandler;sendPacket(Lnet/minecraft/network/packet/Packet;)V")
    )
    private boolean modifySendClientTickEndPacket(ClientPlayNetworkHandler instance, Packet packet) {
        return Boolean.TRUE.equals(shouldLocalTick.get());
    }

    @WrapWithCondition(
            method = "tick",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/network/ClientConnection;tick()V")
    )
    private boolean modifyClientIntegratedServerTick(ClientConnection instance) {
        return Boolean.TRUE.equals(shouldLocalTick.get());
    }

    @Inject(
            method = "render",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/GameRenderer;render(Lnet/minecraft/client/render/RenderTickCounter;Z)V")
    )
    private void beforeGameRendererRender(boolean tick, CallbackInfo ci) {
        TemporalDisjunctionMod.baseTickProgress = this.renderTickCounter.getTickProgress(false);
    }

    @ModifyArgs(
            method="render",
            at= @At(value = "INVOKE", target = "Lnet/minecraft/client/render/GameRenderer;render(Lnet/minecraft/client/render/RenderTickCounter;Z)V")
    )
    private void modifyGameRendererRender(Args args) {
        if (player != null) {
            RenderTickCounter regionRenderTickCounter = TemporalDisjunctionUnitClient.getRenderTickCounterOf(player.getEntityPos());
            if (TemporalDisjunctionUnitClient.isPlayerImmune(player) || regionRenderTickCounter == null) {
                regionRenderTickCounter = this.renderTickCounter;
            }
            args.set(0, regionRenderTickCounter);
        }
    }

    @ModifyArgs(
            method="render",
            at= @At(value = "INVOKE", target = "Lnet/minecraft/client/sound/SoundManager;pauseAllExcept([Lnet/minecraft/sound/SoundCategory;)V")
    )
    private void modifySoundManagerPauseAllExcept(Args args) {
        args.set(0, new SoundCategory[]{
           SoundCategory.MUSIC,
           SoundCategory.UI,
           SoundCategory.RECORDS
        });
    }

    @Inject(
            method = "render",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/RenderTickCounter$Dynamic;tick(Z)V")
    )
    private void beforeRenderTickCounterDynamicTick(boolean tick, CallbackInfo ci) {
        TemporalDisjunctionUnitClient.tickRenderTickerCounters(this.paused);
    }


}
