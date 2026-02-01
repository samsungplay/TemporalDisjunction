package com.infiniteplay.temporaldisjunction.mixin;


import com.infiniteplay.temporaldisjunction.RewindEngine;
import com.infiniteplay.temporaldisjunction.MemoryBundle;
import com.infiniteplay.temporaldisjunction.TemporalDisjunctionUnit;
import com.infiniteplay.temporaldisjunction.DisjunctionField;
import net.minecraft.block.entity.EnderChestBlockEntity;
import net.minecraft.entity.ContainerUser;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.inventory.EnderChestInventory;
import net.minecraft.util.math.BlockPos;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(EnderChestInventory.class)
public class EnderChestInventoryMixin {

    @Shadow private @Nullable EnderChestBlockEntity activeBlockEntity;

    @Inject(at=@At(value="HEAD"),method="onClose")
    private void onClose(ContainerUser containerUser, CallbackInfo info) {

        if(this.activeBlockEntity != null && this.activeBlockEntity.getWorld() != null) {


            DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(containerUser.asLivingEntity().getEntityPos(),activeBlockEntity.getWorld().getRegistryKey().getValue().toString());

            if(region == null || !region.isRewind) {
                MemoryBundle memory = new MemoryBundle(MemoryBundle.MemoryType.CLOSE_SCREEN, activeBlockEntity.getWorld().getRegistryKey(), containerUser.asLivingEntity().getEntityPos(), containerUser.asLivingEntity().getUuid(), "enderchest");

                RewindEngine.remember(activeBlockEntity.getWorld().getRegistryKey().getValue().toString(),region == null ? activeBlockEntity.getWorld().getTime() : region.time,memory);

            }
//            TemporalDisjunctionMod.LOGGER.info(this.activeBlockEntity.getWorld().isClient + "@ on close event fired!!! (ENDER CHEST)");
        }
    }
}
