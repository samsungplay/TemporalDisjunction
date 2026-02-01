package com.infiniteplay.temporaldisjunction.mixin;


import com.infiniteplay.temporaldisjunction.ModComponents;
import com.infiniteplay.temporaldisjunction.ModItems;
import com.infiniteplay.temporaldisjunction.TemporalDisjunctionUnit;
import com.infiniteplay.temporaldisjunction.DisjunctionField;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.player.PlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemEntity.class)
public class ItemEntityMixin {

    @Inject(at=@At(value="HEAD"), method="onPlayerCollision", cancellable = true)
    private void onTick(PlayerEntity player, CallbackInfo info) {



        DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(player.getEntityPos(),player.getEntityWorld().getRegistryKey().getValue().toString());
        if(region != null && region.isRewind) {

//            TemporalDisjunctionMod.LOGGER.info("cancelled");
            info.cancel();
        }

    }
}
