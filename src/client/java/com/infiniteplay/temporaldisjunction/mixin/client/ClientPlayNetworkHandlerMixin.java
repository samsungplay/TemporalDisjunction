package com.infiniteplay.temporaldisjunction.mixin.client;

import com.infiniteplay.temporaldisjunction.TemporalDisjunctionMod;
import com.infiniteplay.temporaldisjunction.TemporalDisjunctionModClient;
import com.infiniteplay.temporaldisjunction.packets.WriteMemoryC2SPacket;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientCommonNetworkHandler;
import net.minecraft.client.network.ClientConnectionState;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.network.ClientConnection;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.network.packet.s2c.play.*;
import net.minecraft.registry.DynamicRegistryManager;
import net.minecraft.text.TextCodecs;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPlayNetworkHandler.class)
public abstract class ClientPlayNetworkHandlerMixin extends ClientCommonNetworkHandler {

    @Shadow
    private ClientWorld world;

    @Shadow
    public abstract DynamicRegistryManager.Immutable getRegistryManager();

    @Shadow
    public abstract ClientWorld getWorld();

    protected ClientPlayNetworkHandlerMixin(MinecraftClient client, ClientConnection connection, ClientConnectionState connectionState) {
        super(client, connection, connectionState);
    }


    @Inject(at = @At(value = "HEAD"), method = "onTitleClear")
    private void onClearTitle(ClearTitleS2CPacket packet, CallbackInfo info) {

        if (client.player != null) {

            PacketByteBuf buf = PacketByteBufs.create();

            buf.writeString("cleartitle");

            buf.writeString(this.world.getRegistryKey().getValue().toString());

            buf.writeDouble(client.player.getEntityPos().x);
            buf.writeDouble(client.player.getEntityPos().y);
            buf.writeDouble(client.player.getEntityPos().z);

            buf.writeUuid(client.player.getUuid());

            IInGameHud hud = (IInGameHud) this.client.inGameHud;

            NbtCompound nbt = new NbtCompound();

            if (hud.getTitle() != null)
                nbt.put("title", TextCodecs.CODEC, hud.getTitle());
            if (hud.getSubTitle() != null)
                nbt.put("subtitle", TextCodecs.CODEC, hud.getSubTitle());
            buf.writeNbt(nbt);

            buf.writeInt(hud.getTitleFadeInTicks());
            buf.writeInt(hud.getTitleRemainTicks());
            buf.writeInt(hud.getTitleFadeOutTicks());

            ClientPlayNetworking.send(new WriteMemoryC2SPacket(buf));


            TemporalDisjunctionMod.LOGGER.info("title saved (clear)");
        }
    }


    @Inject(at = @At(value = "HEAD"), method = "onWorldBorderInitialize")
    private void onWorldBorderInit(WorldBorderInitializeS2CPacket packet, CallbackInfo info) {

        if (world != null && world.getWorldBorder() != null) {
            try {

                TemporalDisjunctionModClient.packetExecutor.submit(() -> {
                    PacketByteBuf buf = PacketByteBufs.create();

                    buf.writeString("worldborder");

                    buf.writeString(this.world.getRegistryKey().getValue().toString());

                    buf.writeString("init");

                    buf.writeDouble(this.world.getWorldBorder().getCenterX());
                    buf.writeDouble(this.world.getWorldBorder().getCenterZ());

                    buf.writeLong(packet.getSizeLerpTime());
                    buf.writeDouble(packet.getSizeLerpTarget())
                    ;
                    buf.writeDouble(packet.getSize());
                    buf.writeInt(this.world.getWorldBorder().getMaxRadius());
                    buf.writeInt(this.world.getWorldBorder().getWarningBlocks());
                    buf.writeInt(this.world.getWorldBorder().getWarningTime());

                    ClientPlayNetworking.send(new WriteMemoryC2SPacket(buf));
                });


            } catch (Exception e) {
                e.printStackTrace();
            }
        }

    }

    @Inject(at = @At(value = "HEAD"), method = "onWorldBorderCenterChanged")
    private void onWorldBorderCenter(WorldBorderCenterChangedS2CPacket packet, CallbackInfo info) {

        TemporalDisjunctionModClient.packetExecutor.submit(() -> {
            PacketByteBuf buf = PacketByteBufs.create();

            buf.writeString("worldborder");

            buf.writeString(this.world.getRegistryKey().getValue().toString());

            buf.writeString("center");

            buf.writeDouble(this.world.getWorldBorder().getCenterX());
            buf.writeDouble(this.world.getWorldBorder().getCenterZ());

            ClientPlayNetworking.send(new WriteMemoryC2SPacket(buf));
        });


    }


    @Inject(at = @At(value = "HEAD"), method = "onWorldBorderInterpolateSize")
    private void onWorldBorderInterpolate(WorldBorderInterpolateSizeS2CPacket packet, CallbackInfo info) {

        TemporalDisjunctionModClient.packetExecutor.submit(() -> {
            PacketByteBuf buf = PacketByteBufs.create();

            buf.writeString("worldborder");

            buf.writeString(this.world.getRegistryKey().getValue().toString());

            buf.writeString("interpolate");
            buf.writeDouble(this.world.getWorldBorder().getCenterX());
            buf.writeDouble(this.world.getWorldBorder().getCenterZ());


            buf.writeLong(packet.getSizeLerpTime());
            buf.writeDouble(packet.getSizeLerpTarget());
            buf.writeDouble(packet.getSize());

            ClientPlayNetworking.send(new WriteMemoryC2SPacket(buf));


        });


    }

    @Inject(at = @At(value = "HEAD"), method = "onWorldBorderSizeChanged")
    private void onWorldBorderInterpolate(WorldBorderSizeChangedS2CPacket packet, CallbackInfo info) {

        TemporalDisjunctionModClient.packetExecutor.submit(() -> {
            PacketByteBuf buf = PacketByteBufs.create();

            buf.writeString("worldborder");

            buf.writeString(this.world.getRegistryKey().getValue().toString());

            buf.writeString("size");
            buf.writeDouble(this.world.getWorldBorder().getCenterX());
            buf.writeDouble(this.world.getWorldBorder().getCenterZ());


            buf.writeDouble(this.world.getWorldBorder().getSize());

            ClientPlayNetworking.send(new WriteMemoryC2SPacket(buf));
        });


    }

    @Inject(at = @At(value = "HEAD"), method = "onWorldBorderWarningBlocksChanged")
    private void onWorldBorderInterpolate(WorldBorderWarningBlocksChangedS2CPacket packet, CallbackInfo info) {
        TemporalDisjunctionModClient.packetExecutor.submit(() -> {
            PacketByteBuf buf = PacketByteBufs.create();

            buf.writeString("worldborder");

            buf.writeString(this.world.getRegistryKey().getValue().toString());

            buf.writeString("warningblocks");
            buf.writeDouble(this.world.getWorldBorder().getCenterX());
            buf.writeDouble(this.world.getWorldBorder().getCenterZ());


            buf.writeDouble(this.world.getWorldBorder().getWarningBlocks());

            ClientPlayNetworking.send(new WriteMemoryC2SPacket(buf));
        });


    }

    @Inject(at = @At(value = "HEAD"), method = "onWorldBorderWarningTimeChanged")
    private void onWorldBorderInterpolate(WorldBorderWarningTimeChangedS2CPacket packet, CallbackInfo info) {
        TemporalDisjunctionModClient.packetExecutor.submit(() -> {
            PacketByteBuf buf = PacketByteBufs.create();

            buf.writeString("worldborder");

            buf.writeString(this.world.getRegistryKey().getValue().toString());

            buf.writeString("warningtime");
            buf.writeDouble(this.world.getWorldBorder().getCenterX());
            buf.writeDouble(this.world.getWorldBorder().getCenterZ());


            buf.writeDouble(this.world.getWorldBorder().getWarningTime());

            ClientPlayNetworking.send(new WriteMemoryC2SPacket(buf));
        });

    }


//    @Inject(at = @At(value = "HEAD"), method = "onScreenHandlerPropertyUpdate")
//    private void onScreenHandlerPropertyUpdate(ScreenHandlerPropertyUpdateS2CPacket packet, CallbackInfo info) {


//        if (client.player != null) {
//
//            try {
//                Property property = ((IScreenHandler) client.player.currentScreenHandler).getProperties().get(((ScreenHandlerPropertyUpdateS2CPacket) packet).getPropertyId());
//                int value = property.get();
//
//                PacketByteBuf buf = PacketByteBufs.create();
//
//
//                buf.writeString("screen_property");
//
//                buf.writeString(client.player.getWorld().getRegistryKey().getValue().toString());
//
//                buf.writeDouble(client.player.getPos().x);
//                buf.writeDouble(client.player.getPos().y)
//                ;
//                buf.writeDouble(client.player.getPos().z);
//
//                buf.writeUuid(client.player.getUuid());
//
//                buf.writeInt(packet.getPropertyId());
//
//                buf.writeInt(value);
//
//                buf.writeString(client.player.currentScreenHandler.getClass().getName());
//
//                ClientPlayNetworking.send(new WriteMemoryC2SPacket(buf));
//
//
//            } catch (IndexOutOfBoundsException e) {
//
//            }
//
//        }

//    }

}
