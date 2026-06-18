package com.infiniteplay.temporaldisjunction.mixin.client;

import com.infiniteplay.temporaldisjunction.packets.WriteMemoryC2SPacket;
import io.netty.buffer.Unpooled;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.CreativeModeTab;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(CreativeModeInventoryScreen.class)
public class CreativeInventoryScreenMixin {

    @Shadow private static CreativeModeTab selectedTab;

    @Inject(at=@At(value="HEAD"),method="selectTab")
    private void onSetSelectedTab(CreativeModeTab itemGroup, CallbackInfo info) {
//        TemporalDisjunctionMod.LOGGER.info("item:" + itemGroup.getName());

        Player player = Minecraft.getInstance().player;

        if(player != null) {
            FriendlyByteBuf packet = new FriendlyByteBuf(Unpooled.buffer());
            packet.writeUtf("creativeinventory_selecttab");
            packet.writeUtf(player.level().dimension().identifier().toString());
            packet.writeDouble(player.position().x);
            packet.writeDouble(player.position().y);
            packet.writeDouble(player.position().z);
            packet.writeUUID(player.getUUID());
            CompoundTag nbt = new CompoundTag();
            BuiltInRegistries.CREATIVE_MODE_TAB.byNameCodec()
                    .encodeStart(NbtOps.INSTANCE, selectedTab)
                    .result()
                    .ifPresent(encoded -> nbt.put("itemGroup", encoded));
            packet.writeNbt(nbt);
            ClientPlayNetworking.send(new WriteMemoryC2SPacket(packet));
        }
    }
}
