package com.infiniteplay.temporaldisjunction.mixin.client;

import com.infiniteplay.temporaldisjunction.*;
import com.infiniteplay.temporaldisjunction.packets.WriteMemoryC2SPacket;
import io.netty.buffer.Unpooled;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Gui.class)
public class InGameHudMixin {


    @Shadow
    private @Nullable Component subtitle;

    @Shadow
    private @Nullable Component title;

    @Shadow
    private int titleFadeInTime;

    @Shadow
    private int titleTime;

    @Shadow
    private int titleFadeOutTime;

    @Shadow
    @Final
    private Minecraft minecraft;

    @Shadow
    private int overlayMessageTime;
    @Shadow
    private @Nullable Component overlayMessageString;
    @Shadow private int titleStayTime;
    private boolean first = true;

    private int originalTitleFadeInTime, originalTitleFadeOutTime, originalTitleStayTime;


    @Inject(at = @At(value = "HEAD"), method = "extractRenderState")
    private void onExtractRenderState(GuiGraphicsExtractor extractor, DeltaTracker tickCounter, CallbackInfo ci) {

        if (first) {
            originalTitleFadeInTime = this.titleFadeInTime;
            originalTitleFadeOutTime = this.titleFadeOutTime;
            originalTitleStayTime = this.titleStayTime;
            first = false;
        }

        if (minecraft.player == null) {
            return;
        }

        DisjunctionField region = TemporalDisjunctionUnitClient.getDisjunctionFieldOfClient(minecraft.player.position());

        if (region != null && region.isRewind) {
            this.titleFadeInTime = originalTitleFadeOutTime;
            this.titleFadeOutTime = originalTitleFadeInTime;
        } else {
            this.titleFadeInTime = originalTitleFadeInTime;
            this.titleFadeOutTime = originalTitleFadeOutTime;
        }


    }

    @Inject(at = @At(value = "TAIL"), method = "resetTitleTimes")
    private void onResetTitleTimes(CallbackInfo info) {

        originalTitleFadeInTime = this.titleFadeInTime;
        originalTitleFadeOutTime = this.titleFadeOutTime;
        originalTitleStayTime = this.titleStayTime;

    }


    @Inject(at=@At(value="HEAD"), method="setTimes")
    private void onSetTimes(int fadeInTime, int stayTime, int fadeOutTime, CallbackInfo info) {

        if(minecraft.player == null || minecraft.level == null) {
            return;
        }


        FriendlyByteBuf buf = createBuffer();

        buf.writeUtf("titlefade");

        buf.writeUtf(minecraft.level.dimension().identifier().toString());

        buf.writeDouble(minecraft.player.position().x);
        buf.writeDouble(minecraft.player.position().y);
        buf.writeDouble(minecraft.player.position().z);

        buf.writeUUID(minecraft.player.getUUID());

        buf.writeInt(this.originalTitleFadeInTime);
        buf.writeInt(this.originalTitleFadeOutTime);
        buf.writeInt(this.originalTitleStayTime);


        ClientPlayNetworking.send(new WriteMemoryC2SPacket(buf));


    }

    @Inject(at = @At(value = "TAIL"), method = "setTimes")
    private void onSetTimesEnd(int fadeInTime, int stayTime, int fadeOutTime, CallbackInfo info) {
        originalTitleFadeInTime = fadeInTime;
        originalTitleFadeOutTime = fadeOutTime;
        originalTitleStayTime = stayTime;
    }

    @Inject(at = @At(value = "HEAD"), method = "setSubtitle")
    private void onSetSubTitle(Component subtitle, CallbackInfo info) {


        Minecraft client = Minecraft.getInstance();
        if (client.player != null && client.level != null && this.subtitle != null) {
            FriendlyByteBuf buf = createBuffer();

            buf.writeUtf("cleartitle");

            buf.writeUtf(client.level.dimension().identifier().toString());

            buf.writeDouble(client.player.position().x);
            buf.writeDouble(client.player.position().y);
            buf.writeDouble(client.player.position().z);

            buf.writeUUID(client.player.getUUID());

            CompoundTag nbt = new CompoundTag();

            if (title != null)
                putComponent(nbt, "title", title);
            putComponent(nbt, "subtitle", this.subtitle);

            buf.writeNbt(nbt);


            ClientPlayNetworking.send(new WriteMemoryC2SPacket(buf));


        }
    }

    @Inject(at = @At(value = "HEAD"), method = "setTitle")
    private void onSetTitle(Component title, CallbackInfo info) {


        Minecraft client = Minecraft.getInstance();
        if (client.player != null && client.level != null && this.title != null) {
            FriendlyByteBuf buf = createBuffer();

            buf.writeUtf("cleartitle");

            buf.writeUtf(client.level.dimension().identifier().toString());

            buf.writeDouble(client.player.position().x);
            buf.writeDouble(client.player.position().y);
            buf.writeDouble(client.player.position().z);

            buf.writeUUID(client.player.getUUID());

//            TemporalDisjunctionMod.LOGGER.info("settitle fired; " + title + " :: " + subtitle);
            CompoundTag nbt = new CompoundTag();
            putComponent(nbt, "title", this.title);
            if (subtitle != null)
                putComponent(nbt, "subtitle", subtitle);

            buf.writeNbt(nbt);


            ClientPlayNetworking.send(new WriteMemoryC2SPacket(buf));


        }
    }

    @Inject(at = @At(value = "HEAD"), method = "setOverlayMessage")
    private void onSetOverLayMessage(Component overlayMessage, boolean tinted, CallbackInfo info) {

        Minecraft client = Minecraft.getInstance();
        if (client.player != null && client.level != null && this.overlayMessageString != null) {
            FriendlyByteBuf buf = createBuffer();

            buf.writeUtf("clearoverlaymessage");

            buf.writeUtf(client.level.dimension().identifier().toString());

            buf.writeDouble(client.player.position().x);
            buf.writeDouble(client.player.position().y);
            buf.writeDouble(client.player.position().z);

            buf.writeUUID(client.player.getUUID());

            CompoundTag nbt = new CompoundTag();


//            TemporalDisjunctionMod.LOGGER.info("Set overlay message");
            putComponent(nbt, "overlayMessage", this.overlayMessageString);

            buf.writeNbt(nbt);

            ClientPlayNetworking.send(new WriteMemoryC2SPacket(buf));


        }
    }

    @Inject(at = @At(value = "HEAD"), method = "tick()V")
    private void onTick(CallbackInfo info) {

        int nextOverlayTick = this.overlayMessageTime - 1;

        if (this.overlayMessageTime > 0) {
            if (nextOverlayTick <= 0) {

                Minecraft client = Minecraft.getInstance();
                if (client.player != null && client.level != null && overlayMessageString != null) {
                    FriendlyByteBuf buf = createBuffer();

                    buf.writeUtf("clearoverlaymessage");

                    buf.writeUtf(client.level.dimension().identifier().toString());

                    buf.writeDouble(client.player.position().x);
                    buf.writeDouble(client.player.position().y);
                    buf.writeDouble(client.player.position().z);

                    buf.writeUUID(client.player.getUUID());

                    CompoundTag nbt = new CompoundTag();

                    putComponent(nbt, "overlayMessage", overlayMessageString);

                    buf.writeNbt(nbt);

                    ClientPlayNetworking.send(new WriteMemoryC2SPacket(buf));

//                    TemporalDisjunctionMod.LOGGER.info("overlay message saved");

                }
            }
        }

        int nextTitleTick = this.titleTime - 1;

        if (this.titleTime > 0) {
            if (nextTitleTick <= 0) {

                Minecraft client = Minecraft.getInstance();
                if (client.player != null && client.level != null) {
                    FriendlyByteBuf buf = createBuffer();

                    buf.writeUtf("cleartitle");

                    buf.writeUtf(client.level.dimension().identifier().toString());

                    buf.writeDouble(client.player.position().x);
                    buf.writeDouble(client.player.position().y);
                    buf.writeDouble(client.player.position().z);

                    buf.writeUUID(client.player.getUUID());


                    CompoundTag nbt = new CompoundTag();
                    if (title != null)
                        putComponent(nbt, "title", title);
                    if (subtitle != null)
                        putComponent(nbt, "subtitle", subtitle);
                    buf.writeNbt(nbt);

//                    TemporalDisjunctionMod.LOGGER.info("title saved");

                    ClientPlayNetworking.send(new WriteMemoryC2SPacket(buf));


                }
            }
        }
    }

    private static FriendlyByteBuf createBuffer() {
        return new FriendlyByteBuf(Unpooled.buffer());
    }

    private static void putComponent(CompoundTag tag, String key, Component component) {
        ComponentSerialization.CODEC.encodeStart(NbtOps.INSTANCE, component)
                .result()
                .ifPresent(encoded -> tag.put(key, encoded));
    }
}
