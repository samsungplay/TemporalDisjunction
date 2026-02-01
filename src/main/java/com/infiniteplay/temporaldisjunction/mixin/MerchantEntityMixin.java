package com.infiniteplay.temporaldisjunction.mixin;


import com.infiniteplay.temporaldisjunction.DisjunctionField;
import com.infiniteplay.temporaldisjunction.RewindEngine;
import com.infiniteplay.temporaldisjunction.MemoryBundle;
import com.infiniteplay.temporaldisjunction.TemporalDisjunctionUnit;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.passive.MerchantEntity;
import net.minecraft.entity.passive.PassiveEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.village.TradeOffer;
import net.minecraft.village.TradeOfferList;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MerchantEntity.class)
public abstract class MerchantEntityMixin extends PassiveEntity {

    @Shadow @Nullable protected TradeOfferList offers;

    protected MerchantEntityMixin(EntityType<? extends PassiveEntity> entityType, World world) {
        super(entityType, world);
    }

    private void snapshotOffers() {
        if(!this.getEntityWorld().isClient() && offers != null) {


            TradeOfferList offersDecoded = offers.copy();


            DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(this.getEntityPos(),this.getEntityWorld().getRegistryKey().getValue().toString());

            if(region == null || !region.isRewind) {

                MemoryBundle memory = new MemoryBundle(MemoryBundle.MemoryType.OFFERS_UPDATE,this.getEntityWorld().getRegistryKey(),this.getEntityPos(),this.getUuid(),offersDecoded);

                long time = region == null ? this.getEntityWorld().getTime() : region.time;

                RewindEngine.remember(this.getEntityWorld().getRegistryKey().getValue().toString(),time,memory);

//                TemporalDisjunctionMod.LOGGER.info("offers update memory saved");
            }
        }
    }


    @Inject(at=@At(value="HEAD"),method="trade")
    private void onTrade(TradeOffer tradeOffer, CallbackInfo info)
    {


        snapshotOffers();


    }}
