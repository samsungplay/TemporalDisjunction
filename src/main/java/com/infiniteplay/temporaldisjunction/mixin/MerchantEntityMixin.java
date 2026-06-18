package com.infiniteplay.temporaldisjunction.mixin;

import com.infiniteplay.temporaldisjunction.DisjunctionField;
import com.infiniteplay.temporaldisjunction.MemoryBundle;
import com.infiniteplay.temporaldisjunction.RewindEngine;
import com.infiniteplay.temporaldisjunction.TemporalDisjunctionUnit;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AbstractVillager.class)
public abstract class MerchantEntityMixin extends AgeableMob {

    @Shadow @Nullable protected MerchantOffers offers;

    protected MerchantEntityMixin(EntityType<? extends AgeableMob> entityType, Level world) {
        super(entityType, world);
    }

    private void snapshotOffers() {
        if (!this.level().isClientSide() && offers != null) {
            MerchantOffers offersDecoded = offers.copy();
            DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(
                    this.position(),
                    this.level().dimension().identifier().toString()
            );

            if (region == null || !region.isRewind) {
                MemoryBundle memory = new MemoryBundle(
                        MemoryBundle.MemoryType.OFFERS_UPDATE,
                        this.level().dimension(),
                        this.position(),
                        this.getUUID(),
                        offersDecoded
                );

                long time = region == null ? this.level().getGameTime() : region.time;

                RewindEngine.remember(this.level().dimension().identifier().toString(), time, memory);

//                TemporalDisjunctionMod.LOGGER.info("offers update memory saved");
            }
        }
    }


    @Inject(at = @At(value = "HEAD"), method = "notifyTrade")
    private void onTrade(MerchantOffer tradeOffer, CallbackInfo info) {
        snapshotOffers();
    }
}
