package com.infiniteplay.temporaldisjunction.mixin;

import com.infiniteplay.temporaldisjunction.DisjunctionField;
import com.infiniteplay.temporaldisjunction.TemporalDisjunctionUnit;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemEntity.class)
public class ItemEntityMixin {

    @Inject(at = @At(value = "HEAD"), method = "playerTouch", cancellable = true)
    private void onTick(Player player, CallbackInfo info) {
        DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(player.position(), player.level().dimension().identifier().toString());
        if (region != null && region.isRewind) {
//            TemporalDisjunctionMod.LOGGER.info("cancelled");
            info.cancel();
        }
    }
}
