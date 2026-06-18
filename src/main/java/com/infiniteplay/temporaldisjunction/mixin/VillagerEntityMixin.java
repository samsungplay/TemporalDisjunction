package com.infiniteplay.temporaldisjunction.mixin;

import com.infiniteplay.temporaldisjunction.DisjunctionField;
import com.infiniteplay.temporaldisjunction.MemoryBundle;
import com.infiniteplay.temporaldisjunction.RewindEngine;
import com.infiniteplay.temporaldisjunction.TemporalDisjunctionUnit;
import com.infiniteplay.temporaldisjunction.VillagerEntityAccessor;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.gossip.GossipContainer;
import net.minecraft.world.entity.ai.village.ReputationEventType;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.npc.villager.VillagerData;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Objects;

@Mixin(Villager.class)
public abstract class VillagerEntityMixin extends AbstractVillager implements VillagerEntityAccessor {

    @Shadow
    private int villagerXp;

    @Shadow
    @Final
    private GossipContainer gossips;

    @Shadow
    private long lastGossipTime;

    @Shadow
    private long lastGossipDecayTime;

    @Shadow
    private int updateMerchantTimer;

    @Shadow
    private boolean increaseProfessionLevelOnUpdate;

    @Shadow
    private long lastRestockGameTime;

    @Shadow
    private int numberOfRestocksToday;

    @Shadow
    private long lastRestockCheckDay;

    @Unique
    private VillagerData temporaldisjunction$lastRecordedProgressData;

    @Unique
    private int temporaldisjunction$lastRecordedLevelUpTimer = Integer.MIN_VALUE;

    @Unique
    private boolean temporaldisjunction$lastRecordedLevelingUp;

    @Unique
    private long temporaldisjunction$lastRecordedLastRestockTime = Long.MIN_VALUE;

    @Unique
    private int temporaldisjunction$lastRecordedRestocksToday = Integer.MIN_VALUE;

    @Unique
    private long temporaldisjunction$lastRecordedLastRestockCheckTime = Long.MIN_VALUE;

    protected VillagerEntityMixin(EntityType<? extends AbstractVillager> entityType, Level level) {
        super(entityType, level);
    }

    @Shadow
    public abstract void setGossips(GossipContainer gossipContainer);

    @Shadow
    public abstract VillagerData getVillagerData();

    @Override
    public void setGossip(GossipContainer gossip) {
        this.gossips.clear();
        this.setGossips(gossip);
    }

    @Inject(at = @At("HEAD"), method = "maybeDecayGossip")
    private void onDecayGossip(CallbackInfo info) {
        long time = this.level().getGameTime();
        long lastGossipDecayTimeClone = this.lastGossipDecayTime;

        if (lastGossipDecayTimeClone != 0L && time >= lastGossipDecayTimeClone + 24000L) {
            snapshotGossips();
        }
    }

    @Inject(at = @At("HEAD"), method = "onReputationEventFrom", cancellable = true)
    private void onInteractionWith(ReputationEventType interaction, Entity entity, CallbackInfo info) {
        if (RewindEngine.isReplaying()) {
            info.cancel();
            return;
        }
        snapshotGossips();
    }

    @Inject(at = @At("HEAD"), method = "gossip")
    private void onTalkWithVillager(ServerLevel level, Villager villager, long time, CallbackInfo info) {
        long otherLastGossipTime = ((IVillagerEntity) villager).getGossipStartTime();
        if ((time < this.lastGossipTime || time >= this.lastGossipTime + 1200L)
                && (time < otherLastGossipTime || time >= otherLastGossipTime + 1200L)) {
            snapshotGossips();
        }
    }

    @Inject(at = @At("HEAD"), method = "rewardTradeXp")
    private void onRewardTradeXp(MerchantOffer offer, CallbackInfo info) {
        snapshotProgress();
        snapshotExperience();
    }

    @Inject(at = @At("HEAD"), method = "setVillagerXp")
    private void onSetExperience(int amount, CallbackInfo info) {
        snapshotExperience();
    }

    @Inject(at = @At("HEAD"), method = "customServerAiStep")
    private void onCustomServerAiStep(ServerLevel level, CallbackInfo info) {
        if (this.updateMerchantTimer > 0 || this.increaseProfessionLevelOnUpdate) {
            snapshotProgress();
        }
    }

    @Inject(at = @At("HEAD"), method = "shouldRestock")
    private void onShouldRestock(ServerLevel level, CallbackInfoReturnable<Boolean> cir) {
        snapshotProgress();
    }

    @Inject(at = @At("HEAD"), method = "updateDemand")
    private void onUpdateDemandBonus(CallbackInfo info) {
        snapshotOffers();
    }

    @Inject(at = @At("HEAD"), method = "restock")
    private void onRestockAndUpdateDemandBonus(CallbackInfo info) {
        snapshotProgress();
        snapshotOffers();
    }

    @Inject(at = @At("HEAD"), method = "updateSpecialPrices")
    private void onUpdateSpecialPrices(Player player, CallbackInfo info) {
        snapshotOffers();
    }

    @Inject(at = @At("HEAD"), method = "resetSpecialPrices")
    private void onResetSpecialPrices(CallbackInfo info) {
        snapshotOffers();
    }

    @Inject(at = @At("HEAD"), method = "updateTrades")
    private void onFillRecipes(ServerLevel level, CallbackInfo info) {
        snapshotOffers();
    }

    @Inject(at = @At("HEAD"), method = "resetNumberOfRestocks")
    private void onResetNumberOfRestocks(CallbackInfo info) {
        snapshotProgress();
    }

    @Unique
    private void snapshotExperience() {
        if (!this.level().isClientSide()) {
            DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(
                    this.position(),
                    this.level().dimension().identifier().toString()
            );

            if (region == null || !region.isRewind) {
                MemoryBundle memory = new MemoryBundle(
                        MemoryBundle.MemoryType.VILLAGER_EXP_UPDATE,
                        this.level().dimension(),
                        this.position(),
                        this.getUUID(),
                        this.villagerXp
                );

                long time = region == null ? this.level().getGameTime() : region.time;
                RewindEngine.remember(this.level().dimension().identifier().toString(), time, memory);
            }
        }
    }

    @Unique
    private void snapshotGossips() {
        if (!this.level().isClientSide()) {
            DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(
                    this.position(),
                    this.level().dimension().identifier().toString()
            );

            CompoundTag nbt = new CompoundTag();
            nbt.store("gossips", GossipContainer.CODEC, this.gossips.copy());

            if (region == null || !region.isRewind) {
                MemoryBundle memory = new MemoryBundle(
                        MemoryBundle.MemoryType.VILLAGER_GOSSIPS_UPDATE,
                        this.level().dimension(),
                        this.position(),
                        this.getUUID(),
                        nbt,
                        this.lastGossipTime,
                        this.lastGossipDecayTime
                );

                long time = region == null ? this.level().getGameTime() : region.time;
                RewindEngine.remember(this.level().dimension().identifier().toString(), time, memory);
            }
        }
    }

    @Unique
    private void snapshotProgress() {
        if (!this.level().isClientSide()) {
            DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(
                    this.position(),
                    this.level().dimension().identifier().toString()
            );

            if (region == null || !region.isRewind) {
                VillagerData data = this.getVillagerData();
                if (temporaldisjunction$isDuplicateProgressSnapshot(data)) {
                    return;
                }
                MemoryBundle memory = new MemoryBundle(
                        MemoryBundle.MemoryType.VILLAGER_PROGRESS_UPDATE,
                        this.level().dimension(),
                        this.position(),
                        this.getUUID(),
                        data,
                        this.updateMerchantTimer,
                        this.increaseProfessionLevelOnUpdate,
                        this.lastRestockGameTime,
                        this.numberOfRestocksToday,
                        this.lastRestockCheckDay
                );

                long time = region == null ? this.level().getGameTime() : region.time;
                RewindEngine.remember(this.level().dimension().identifier().toString(), time, memory);
                temporaldisjunction$rememberProgressSnapshot(data);
            }
        }
    }

    @Unique
    private boolean temporaldisjunction$isDuplicateProgressSnapshot(VillagerData data) {
        return Objects.equals(this.temporaldisjunction$lastRecordedProgressData, data)
                && this.temporaldisjunction$lastRecordedLevelUpTimer == this.updateMerchantTimer
                && this.temporaldisjunction$lastRecordedLevelingUp == this.increaseProfessionLevelOnUpdate
                && this.temporaldisjunction$lastRecordedLastRestockTime == this.lastRestockGameTime
                && this.temporaldisjunction$lastRecordedRestocksToday == this.numberOfRestocksToday
                && this.temporaldisjunction$lastRecordedLastRestockCheckTime == this.lastRestockCheckDay;
    }

    @Unique
    private void temporaldisjunction$rememberProgressSnapshot(VillagerData data) {
        this.temporaldisjunction$lastRecordedProgressData = data;
        this.temporaldisjunction$lastRecordedLevelUpTimer = this.updateMerchantTimer;
        this.temporaldisjunction$lastRecordedLevelingUp = this.increaseProfessionLevelOnUpdate;
        this.temporaldisjunction$lastRecordedLastRestockTime = this.lastRestockGameTime;
        this.temporaldisjunction$lastRecordedRestocksToday = this.numberOfRestocksToday;
        this.temporaldisjunction$lastRecordedLastRestockCheckTime = this.lastRestockCheckDay;
    }

    @Unique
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
            }
        }
    }
}
