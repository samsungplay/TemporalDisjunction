package com.infiniteplay.temporaldisjunction.mixin;


import com.infiniteplay.temporaldisjunction.RewindEngine;
import com.infiniteplay.temporaldisjunction.MemoryBundle;
import com.infiniteplay.temporaldisjunction.TemporalDisjunctionUnit;
import com.infiniteplay.temporaldisjunction.DisjunctionField;
import net.minecraft.world.entity.ContainerUser;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.inventory.PlayerEnderChestContainer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.EnderChestBlockEntity;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerEnderChestContainer.class)
public class EnderChestInventoryMixin {

    @Shadow private @Nullable EnderChestBlockEntity activeChest;

    @Inject(at = @At(value = "HEAD"), method = "stopOpen")
    private void onClose(ContainerUser containerUser, CallbackInfo info) {

        if(this.activeChest != null && this.activeChest.getLevel() != null) {

            Level level = this.activeChest.getLevel();
            LivingEntity livingEntity = containerUser.getLivingEntity();

            DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(
                    livingEntity.position(),
                    level.dimension().identifier().toString()
            );

            if(region == null || !region.isRewind) {
                MemoryBundle memory = new MemoryBundle(
                        MemoryBundle.MemoryType.CLOSE_SCREEN,
                        level.dimension(),
                        livingEntity.position(),
                        livingEntity.getUUID(),
                        "enderchest"
                );

                RewindEngine.remember(level.dimension().identifier().toString(), region == null ? level.getGameTime() : region.time, memory);

            }
//            TemporalDisjunctionMod.LOGGER.info(this.activeBlockEntity.getWorld().isClient + "@ on close event fired!!! (ENDER CHEST)");
        }
    }
}
