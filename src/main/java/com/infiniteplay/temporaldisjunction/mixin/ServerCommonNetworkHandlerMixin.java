package com.infiniteplay.temporaldisjunction.mixin;


import com.infiniteplay.temporaldisjunction.*;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.s2c.play.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerCommonNetworkHandler;
import net.minecraft.server.network.ServerPlayNetworkHandler;
import net.minecraft.server.network.ServerPlayerEntity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerCommonNetworkHandler.class)
public abstract class ServerCommonNetworkHandlerMixin {



    @Shadow @Final protected MinecraftServer server;

    @Inject(at = @At(value = "HEAD"), method = "sendPacket")
    private void onSendPacket(Packet<?> packet, CallbackInfo ci) {



        if ((Object) this instanceof ServerPlayNetworkHandler) {
            ServerPlayNetworkHandler playHandler = (ServerPlayNetworkHandler) (Object) this;
            ServerPlayerEntity player = playHandler.getPlayer();

            if (packet instanceof OpenMountScreenS2CPacket) {

//            player.sendMessage(new LiteralText("open horse screen!  " ), false);

                String dimension = player.getEntityWorld().getRegistryKey().getValue().toString();
                DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(player.getEntityPos(), dimension);

                if (region == null || !region.isRewind) {

                    long time = region == null ? player.getEntityWorld().getTime() : region.time;

                    MemoryBundle memory = new MemoryBundle(MemoryBundle.MemoryType.OPEN_SCREEN, player.getEntityWorld().getRegistryKey(), player.getEntityPos(), player.getUuid());

                    RewindEngine.remember(dimension, time, memory);
                }

            } else if (packet instanceof OpenScreenS2CPacket) {
//            player.sendMessage(new LiteralText("open screen1" + ((OpenScreenS2CPacket) packet).getScreenHandlerType()),false);


                String dimension = player.getEntityWorld().getRegistryKey().getValue().toString();
                DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(player.getEntityPos(), dimension);

                if (region == null || !region.isRewind) {

                    long time = region == null ? player.getEntityWorld().getTime() : region.time;

                    MemoryBundle memory = new MemoryBundle(MemoryBundle.MemoryType.OPEN_SCREEN, player.getEntityWorld().getRegistryKey(), player.getEntityPos(), player.getUuid());

                    RewindEngine.remember(dimension, time, memory);
                }
            } else if (packet instanceof SetTradeOffersS2CPacket) {
                //TemporalDisjunctionMod.LOGGER.info("set trade offers packet fired!" + ((SetTradeOffersS2CPacket) packet).getExperience() + "," + ((SetTradeOffersS2CPacket) packet).getLevelProgress() + "," + ((SetTradeOffersS2CPacket) packet).isLeveled() + "," + ((SetTradeOffersS2CPacket) packet).isRefreshable());
            }

        }


    }
}
