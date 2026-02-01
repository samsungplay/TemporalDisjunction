package com.infiniteplay.temporaldisjunction.mixin.client;

import com.infiniteplay.temporaldisjunction.packets.WriteMemoryC2SPacket;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ingame.CreativeInventoryScreen;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemGroup;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.registry.Registries;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(CreativeInventoryScreen.class)
public class CreativeInventoryScreenMixin {

    @Shadow private static ItemGroup selectedTab;

    @Inject(at=@At(value="HEAD"),method="setSelectedTab")
    private void onSetSelectedTab(ItemGroup itemGroup, CallbackInfo info) {
//        TemporalDisjunctionMod.LOGGER.info("item:" + itemGroup.getName());

        PlayerEntity player = MinecraftClient.getInstance().player;

        if(player != null) {
            PacketByteBuf packet = PacketByteBufs.create();
            packet.writeString("creativeinventory_selecttab");
            packet.writeString(player.getEntityWorld().getRegistryKey().getValue().toString());
            packet.writeDouble(player.getEntityPos().x);
            packet.writeDouble(player.getEntityPos().y);
            packet.writeDouble(player.getEntityPos().z);
            packet.writeUuid(player.getUuid());
            NbtCompound nbt = new NbtCompound();
            nbt.put("itemGroup", Registries.ITEM_GROUP.getCodec(), selectedTab);
            packet.writeNbt(nbt);
            ClientPlayNetworking.send(new WriteMemoryC2SPacket(packet));
        }
    }
}
