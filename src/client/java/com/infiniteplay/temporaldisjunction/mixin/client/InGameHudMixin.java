package com.infiniteplay.temporaldisjunction.mixin.client;

import com.infiniteplay.temporaldisjunction.*;
import com.infiniteplay.temporaldisjunction.packets.WriteMemoryC2SPacket;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.text.*;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(InGameHud.class)
public class InGameHudMixin {


    @Shadow
    private @Nullable Text subtitle;

    @Shadow
    private @Nullable Text title;

    @Shadow
    private int titleFadeInTicks;

    @Shadow
    private int titleRemainTicks;

    @Shadow
    private int titleFadeOutTicks;

    @Shadow
    @Final
    private MinecraftClient client;

    @Shadow
    private int overlayRemaining;
    @Shadow
    private @Nullable Text overlayMessage;
    @Shadow private int titleStayTicks;
    private boolean first = true;

    private int originalTitleFadeInTicks, originalTitleFadeOutTicks, originalTitleStayTicks;


    @Inject(at = @At(value = "HEAD"), method = "render")
    private void onRender(DrawContext context, RenderTickCounter tickCounter, CallbackInfo ci) {

        if (first) {
            originalTitleFadeInTicks = this.titleFadeInTicks;
            originalTitleFadeOutTicks = this.titleFadeOutTicks;
            originalTitleStayTicks = this.titleStayTicks;
            first = false;
        }

        DisjunctionField region = TemporalDisjunctionUnitClient.getDisjunctionFieldOfClient(client.player.getEntityPos());


        if (region != null && region.isRewind) {
            this.titleFadeInTicks = originalTitleFadeOutTicks;
            this.titleFadeOutTicks = originalTitleFadeInTicks;
        } else {
            this.titleFadeInTicks = originalTitleFadeInTicks;
            this.titleFadeOutTicks = originalTitleFadeOutTicks;
        }


    }

    @Inject(at = @At(value = "TAIL"), method = "setDefaultTitleFade")
    private void onSetDefaultTitleFade(CallbackInfo info) {

        originalTitleFadeInTicks = this.titleFadeInTicks;
        originalTitleFadeOutTicks = this.titleFadeOutTicks;

    }


    @Inject(at=@At(value="HEAD"), method="setTitleTicks")
    private void onSetTitleTicks(CallbackInfo info) {

        if(client.player == null || client.world == null) {
            return;
        }


        PacketByteBuf buf = PacketByteBufs.create();

        buf.writeString("titlefade");

        buf.writeString(client.world.getRegistryKey().getValue().toString());

        buf.writeDouble(client.player.getEntityPos().x);
        buf.writeDouble(client.player.getEntityPos().y);
        buf.writeDouble(client.player.getEntityPos().z);

        buf.writeUuid(client.player.getUuid());

        buf.writeInt(this.originalTitleFadeInTicks);
        buf.writeInt(this.originalTitleFadeOutTicks);
        buf.writeInt(this.originalTitleStayTicks);


        ClientPlayNetworking.send(new WriteMemoryC2SPacket(buf));


    }

    @Inject(at = @At(value = "TAIL"), method = "setTitleTicks")
    private void onSetTitleTicksEnd(int fadeInTicks, int remainTicks, int fadeOutTicks, CallbackInfo info) {
        originalTitleFadeInTicks = fadeInTicks;
        originalTitleFadeOutTicks = fadeOutTicks;
        originalTitleStayTicks = remainTicks;
    }

    @Inject(at = @At(value = "HEAD"), method = "setSubtitle")
    private void onSetSubTitle(Text subtitle, CallbackInfo info) {


        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player != null && client.world != null && this.subtitle != null) {
            PacketByteBuf buf = PacketByteBufs.create();

            buf.writeString("cleartitle");

            buf.writeString(client.world.getRegistryKey().getValue().toString());

            buf.writeDouble(client.player.getEntityPos().x);
            buf.writeDouble(client.player.getEntityPos().y);
            buf.writeDouble(client.player.getEntityPos().z);

            buf.writeUuid(client.player.getUuid());

            NbtCompound nbt = new NbtCompound();

            if (title != null)
                nbt.put("title", TextCodecs.CODEC, title);
            nbt.put("subtitle", TextCodecs.CODEC, this.subtitle);

            buf.writeNbt(nbt);


            ClientPlayNetworking.send(new WriteMemoryC2SPacket(buf));


        }
    }

    @Inject(at = @At(value = "HEAD"), method = "setTitle")
    private void onSetTitle(Text title, CallbackInfo info) {


        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player != null && client.world != null && this.title != null) {
            PacketByteBuf buf = PacketByteBufs.create();

            buf.writeString("cleartitle");

            buf.writeString(client.world.getRegistryKey().getValue().toString());

            buf.writeDouble(client.player.getEntityPos().x);
            buf.writeDouble(client.player.getEntityPos().y);
            buf.writeDouble(client.player.getEntityPos().z);

            buf.writeUuid(client.player.getUuid());

//            TemporalDisjunctionMod.LOGGER.info("settitle fired; " + title + " :: " + subtitle);
            NbtCompound nbt = new NbtCompound();
            nbt.put("title", TextCodecs.CODEC, this.title);
            if (subtitle != null)
                nbt.put("subtitle", TextCodecs.CODEC, subtitle);

            buf.writeNbt(nbt);


            ClientPlayNetworking.send(new WriteMemoryC2SPacket(buf));


        }
    }

    @Inject(at = @At(value = "HEAD"), method = "setOverlayMessage")
    private void onSetOverLayMessage(Text overlayMessage, boolean tinted, CallbackInfo info) {

        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player != null && client.world != null && this.overlayMessage != null) {
            PacketByteBuf buf = PacketByteBufs.create();

            buf.writeString("clearoverlaymessage");

            buf.writeString(client.world.getRegistryKey().getValue().toString());

            buf.writeDouble(client.player.getEntityPos().x);
            buf.writeDouble(client.player.getEntityPos().y);
            buf.writeDouble(client.player.getEntityPos().z);

            buf.writeUuid(client.player.getUuid());

            NbtCompound nbt = new NbtCompound();


//            TemporalDisjunctionMod.LOGGER.info("Set overlay message");
            nbt.put("overlayMessage", TextCodecs.CODEC, this.overlayMessage);

            buf.writeNbt(nbt);

            ClientPlayNetworking.send(new WriteMemoryC2SPacket(buf));


        }
    }

    @Inject(at = @At(value = "HEAD"), method = "tick()V")
    private void onTick(CallbackInfo info) {

        int nextOverlayTick = this.overlayRemaining - 1;

        if (this.overlayRemaining > 0) {
            if (nextOverlayTick <= 0) {

                MinecraftClient client = MinecraftClient.getInstance();
                if (client.player != null && client.world != null) {
                    PacketByteBuf buf = PacketByteBufs.create();

                    buf.writeString("clearoverlaymessage");

                    buf.writeString(client.world.getRegistryKey().getValue().toString());

                    buf.writeDouble(client.player.getEntityPos().x);
                    buf.writeDouble(client.player.getEntityPos().y);
                    buf.writeDouble(client.player.getEntityPos().z);

                    buf.writeUuid(client.player.getUuid());

                    NbtCompound nbt = new NbtCompound();

                    nbt.put("overlayMessage", TextCodecs.CODEC, overlayMessage);

                    buf.writeNbt(nbt);

                    ClientPlayNetworking.send(new WriteMemoryC2SPacket(buf));

//                    TemporalDisjunctionMod.LOGGER.info("overlay message saved");

                }
            }
        }

        int nextTitleTick = this.titleRemainTicks - 1;

        if (this.titleRemainTicks > 0) {
            if (nextTitleTick <= 0) {

                MinecraftClient client = MinecraftClient.getInstance();
                if (client.player != null && client.world != null) {
                    PacketByteBuf buf = PacketByteBufs.create();

                    buf.writeString("cleartitle");

                    buf.writeString(client.world.getRegistryKey().getValue().toString());

                    buf.writeDouble(client.player.getEntityPos().x);
                    buf.writeDouble(client.player.getEntityPos().y);
                    buf.writeDouble(client.player.getEntityPos().z);

                    buf.writeUuid(client.player.getUuid());


                    NbtCompound nbt = new NbtCompound();
                    if (title != null)
                        nbt.put("title", TextCodecs.CODEC, title);
                    if (subtitle != null)
                        nbt.put("subtitle", TextCodecs.CODEC, subtitle);
                    buf.writeNbt(nbt);

//                    TemporalDisjunctionMod.LOGGER.info("title saved");

                    ClientPlayNetworking.send(new WriteMemoryC2SPacket(buf));


                }
            }
        }
    }
}
