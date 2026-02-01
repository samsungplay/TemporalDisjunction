package com.infiniteplay.temporaldisjunction.mixin;


import com.infiniteplay.temporaldisjunction.*;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.DynamicOps;
import net.minecraft.entity.ai.brain.Brain;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityInteraction;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.passive.MerchantEntity;
import net.minecraft.entity.passive.VillagerEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtOps;
import net.minecraft.registry.RegistryOps;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.village.TradeOffer;
import net.minecraft.village.TradeOfferList;
import net.minecraft.village.VillagerGossips;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(VillagerEntity.class)
public abstract class VillagerEntityMixin extends MerchantEntity implements VillagerEntityAccessor {

    @Shadow
    private int experience;

    @Shadow
    @Mutable
    private VillagerGossips gossip;

    @Shadow
    private long gossipStartTime;

    @Shadow
    private long lastGossipDecayTime;

    public VillagerEntityMixin(EntityType<? extends MerchantEntity> entityType, World world) {
        super(entityType, world);
    }

    @Inject(
            method = "initBrain",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/entity/ai/brain/Brain;refreshActivities(Lnet/minecraft/world/attribute/WorldEnvironmentAttributeAccess;JLnet/minecraft/util/math/Vec3d;)V",
                    shift = At.Shift.BEFORE
            )
    )
    private void beforeInitBrainRefresh(Brain<VillagerEntity> brain, CallbackInfo info) {
        BrainActivityContext.set(this);
    }

    @Inject(
            method = "initBrain",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/entity/ai/brain/Brain;refreshActivities(Lnet/minecraft/world/attribute/WorldEnvironmentAttributeAccess;JLnet/minecraft/util/math/Vec3d;)V",
                    shift = At.Shift.AFTER
            )
    )
    private void afterInitBrainRefresh(Brain<VillagerEntity> brain, CallbackInfo info) {
        BrainActivityContext.clear();
    }

    @Override
    public void setGossip(VillagerGossips gossip) {
        this.gossip = gossip;
    }

    @Inject(at = @At(value = "HEAD"), method = "decayGossip")
    private void onDecayGossip(CallbackInfo info) {


        long l = this.getEntityWorld().getTime();

        long lastGossipDecayTimeClone = this.lastGossipDecayTime;


        if (lastGossipDecayTimeClone == 0L) {
            lastGossipDecayTimeClone = l;
        } else if (l >= lastGossipDecayTimeClone + 24000L) {

            snapshotGossips();

        }


    }

    @Inject(at = @At(value = "HEAD"), method = "onInteractionWith")
    private void onInteractionWith(EntityInteraction interaction, Entity entity, CallbackInfo info) {

        snapshotGossips();

    }

    @Inject(at = @At(value = "HEAD"), method = "talkWithVillager")
    private void onTalkWithVillager(ServerWorld world, VillagerEntity villager, long time, CallbackInfo info) {


        if ((time < this.gossipStartTime || time >= this.gossipStartTime + 1200L) && (time < ((IVillagerEntity) villager).getGossipStartTime() || time >= ((IVillagerEntity) villager).getGossipStartTime() + 1200L)) {
            snapshotGossips();
        }


    }


    @Inject(at = @At(value = "HEAD"), method = "afterUsing")
    private void onSetExperience(TradeOffer offer, CallbackInfo info) {
        if (!this.getEntityWorld().isClient()) {
            DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(this.getEntityPos(), this.getEntityWorld().getRegistryKey().getValue().toString());

            if (region == null || !region.isRewind) {

                MemoryBundle memory = new MemoryBundle(MemoryBundle.MemoryType.VILLAGER_EXP_UPDATE, this.getEntityWorld().getRegistryKey(), this.getEntityPos(), this.getUuid(), this.experience);

                long time = region == null ? this.getEntityWorld().getTime() : region.time;

                RewindEngine.remember(this.getEntityWorld().getRegistryKey().getValue().toString(), time, memory);

                //TemporalDisjunctionMod.LOGGER.info("exp update memory saved");
            }

        }
    }

    @Inject(at = @At(value = "HEAD"), method = "setExperience")
    private void onSetExperience(int amount, CallbackInfo info) {
        if (!this.getEntityWorld().isClient()) {
            DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(this.getEntityPos(), this.getEntityWorld().getRegistryKey().getValue().toString());

            if (region == null || !region.isRewind) {

                MemoryBundle memory = new MemoryBundle(MemoryBundle.MemoryType.VILLAGER_EXP_UPDATE, this.getEntityWorld().getRegistryKey(), this.getEntityPos(), this.getUuid(), this.experience);

                long time = region == null ? this.getEntityWorld().getTime() : region.time;

                RewindEngine.remember(this.getEntityWorld().getRegistryKey().getValue().toString(), time, memory);

                //TemporalDisjunctionMod.LOGGER.info("exp update memory saved");
            }

        }
    }

    @Unique
    private void snapshotGossips() {
        if (!this.getEntityWorld().isClient() && offers != null) {
            DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(this.getEntityPos(), this.getEntityWorld().getRegistryKey().getValue().toString());

            NbtCompound nbt = new NbtCompound();

            nbt.put("gossips", VillagerGossips.CODEC, gossip);


//            VillagerGossips gossips = new VillagerGossips();
//
//            gossips.deserialize(dynamic);

            if (region == null || !region.isRewind) {

                MemoryBundle memory = new MemoryBundle(MemoryBundle.MemoryType.VILLAGER_GOSSIPS_UPDATE, this.getEntityWorld().getRegistryKey(), this.getEntityPos(), this.getUuid(), nbt);

                long time = region == null ? this.getEntityWorld().getTime() : region.time;

                RewindEngine.remember(this.getEntityWorld().getRegistryKey().getValue().toString(), time, memory);

                //TemporalDisjunctionMod.LOGGER.info("gossips update memory saved");
            }

        }

    }

    @Unique
    private void snapshotOffers() {
        if (!this.getEntityWorld().isClient() && offers != null) {

            TradeOfferList offersDecoded = offers.copy();

            DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(this.getEntityPos(), this.getEntityWorld().getRegistryKey().getValue().toString());

            if (region == null || !region.isRewind) {

                MemoryBundle memory = new MemoryBundle(MemoryBundle.MemoryType.OFFERS_UPDATE, this.getEntityWorld().getRegistryKey(), this.getEntityPos(), this.getUuid(), offersDecoded);

                long time = region == null ? this.getEntityWorld().getTime() : region.time;

                RewindEngine.remember(this.getEntityWorld().getRegistryKey().getValue().toString(), time, memory);

                //TemporalDisjunctionMod.LOGGER.info("offers update memory saved");
            }
        }
    }


    @Inject(at = @At(value = "HEAD"), method = "clearSpecialPrices")
    private void onClearSpecialPrices(CallbackInfo info) {

//        snapshotOffers();

    }

    @Inject(at = @At(value = "HEAD"), method = "updateDemandBonus")
    private void onUpdateDemandBonus(CallbackInfo info) {

        snapshotOffers();

    }

    @Inject(at = @At(value = "HEAD"), method = "restockAndUpdateDemandBonus")
    private void onRestockAndUpdateDemandBonus(CallbackInfo info) {

        snapshotOffers();

    }

    @Inject(at = @At(value = "HEAD"), method = "prepareOffersFor")
    private void onPrepareOffersFor(CallbackInfo info) {

//        snapshotOffers();

    }

    @Inject(at = @At(value = "HEAD"), method = "fillRecipes")
    private void onFillRecipes(CallbackInfo info) {

        snapshotOffers();

    }


}
