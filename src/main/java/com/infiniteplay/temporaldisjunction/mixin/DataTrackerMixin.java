package com.infiniteplay.temporaldisjunction.mixin;

import com.infiniteplay.temporaldisjunction.LivingEntityAccessor;
import com.infiniteplay.temporaldisjunction.RewindEngine;
import com.infiniteplay.temporaldisjunction.MemoryBundle;
import com.infiniteplay.temporaldisjunction.DisjunctionField;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.SyncedDataHolder;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.apache.commons.lang3.ObjectUtils;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import static com.infiniteplay.temporaldisjunction.TemporalDisjunctionUnit.getDisjunctionFieldOf;

@Mixin(SynchedEntityData.class)
public abstract class DataTrackerMixin {
    @Shadow
    protected abstract <T> SynchedEntityData.DataItem<T> getItem(EntityDataAccessor<T> trackedData);

    @Shadow
    @Final
    private SyncedDataHolder entity;

    @Inject(at = @At(value = "HEAD"), method = "set(Lnet/minecraft/network/syncher/EntityDataAccessor;Ljava/lang/Object;)V")
    private <T> void onSet(EntityDataAccessor<T> key, T value, CallbackInfo info) {

        if(entity instanceof LivingEntity && ((LivingEntityAccessor)entity).getTemporalInsulationTrackedDataKey().equals(key)) {
            return;
        }

        SynchedEntityData.DataItem<T> entry = this.getItem(key);

        if (entity instanceof Entity trackedEntity && ObjectUtils.notEqual(value, entry.getValue()) && !trackedEntity.level().isClientSide()) {

            DisjunctionField region = getDisjunctionFieldOf(
                    trackedEntity.position(),
                    trackedEntity.level().dimension().identifier().toString()
            );

            if (region == null || !region.isRewind) {

                long time = region == null ? trackedEntity.level().getGameTime() : region.time;

                MemoryBundle memory = new MemoryBundle(
                        MemoryBundle.MemoryType.ENTITY_DATA,
                        trackedEntity.getUUID(),
                        trackedEntity.level().dimension(),
                        trackedEntity.position(),
                        key,
                        entry.getValue()
                );
                RewindEngine.remember(trackedEntity.level().dimension().identifier().toString(), time, memory);

            }

        }

    }
}
