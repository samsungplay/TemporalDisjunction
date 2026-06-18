package com.infiniteplay.temporaldisjunction.mixin.client;

import com.infiniteplay.temporaldisjunction.TemporalDisjunctionMod;
import com.infiniteplay.temporaldisjunction.packets.WriteMemoryC2SPacket;
import io.netty.buffer.Unpooled;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientCommonPacketListenerImpl;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.CommonListenerCookie;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.Connection;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.protocol.game.ClientboundClearTitlesPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPacketListener.class)
public abstract class ClientPlayNetworkHandlerMixin extends ClientCommonPacketListenerImpl {

    @Shadow
    public abstract ClientLevel getLevel();

    protected ClientPlayNetworkHandlerMixin(Minecraft minecraft, Connection connection, CommonListenerCookie cookie) {
        super(minecraft, connection, cookie);
    }


    @Inject(at = @At(value = "HEAD"), method = "handleTitlesClear")
    private void onClearTitle(ClientboundClearTitlesPacket packet, CallbackInfo info) {

        if (minecraft.player != null) {

            FriendlyByteBuf buf = createBuffer();

            buf.writeUtf("cleartitle");

            buf.writeUtf(this.getLevel().dimension().identifier().toString());

            buf.writeDouble(minecraft.player.position().x);
            buf.writeDouble(minecraft.player.position().y);
            buf.writeDouble(minecraft.player.position().z);

            buf.writeUUID(minecraft.player.getUUID());

            IInGameHud hud = (IInGameHud) this.minecraft.gui;

            CompoundTag nbt = new CompoundTag();

            if (hud.getTitle() != null)
                putComponent(nbt, "title", hud.getTitle());
            if (hud.getSubTitle() != null)
                putComponent(nbt, "subtitle", hud.getSubTitle());
            buf.writeNbt(nbt);

            buf.writeInt(hud.getTitleFadeInTicks());
            buf.writeInt(hud.getTitleRemainTicks());
            buf.writeInt(hud.getTitleFadeOutTicks());

            ClientPlayNetworking.send(new WriteMemoryC2SPacket(buf));


            TemporalDisjunctionMod.LOGGER.info("title saved (clear)");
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
