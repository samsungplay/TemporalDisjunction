package com.infiniteplay.temporaldisjunction.mixin;

import com.infiniteplay.temporaldisjunction.LivingEntityAccessor;
import com.infiniteplay.temporaldisjunction.RewindEngine;
import com.infiniteplay.temporaldisjunction.MemoryBundle;
import com.infiniteplay.temporaldisjunction.DisjunctionField;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.data.DataTracked;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import org.apache.commons.lang3.ObjectUtils;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import static com.infiniteplay.temporaldisjunction.TemporalDisjunctionUnit.getDisjunctionFieldOf;

@Mixin(DataTracker.class)
public abstract class DataTrackerMixin {
    @Shadow
    protected abstract <T> DataTracker.Entry<T> getEntry(TrackedData<T> trackedData);

    @Shadow
    @Final
    private DataTracked trackedEntity;

    @Inject(at = @At(value = "HEAD"), method = "set")
    private <T> void onSet(TrackedData<T> key, T value, CallbackInfo info) {

        if(trackedEntity instanceof LivingEntity && ((LivingEntityAccessor)trackedEntity).getTemporalInsulationTrackedDataKey().equals(key)) {
            return;
        }

        DataTracker.Entry<T> entry = this.getEntry(key);

        if (trackedEntity instanceof Entity && ObjectUtils.notEqual(value, entry.get()) && !((Entity) trackedEntity).getEntityWorld().isClient()) {
            Entity entity = (Entity) trackedEntity;

            DisjunctionField region = getDisjunctionFieldOf(entity.getEntityPos(), entity.getEntityWorld().getRegistryKey().getValue().toString());

            if (region == null || !region.isRewind) {

                long time = region == null ? entity.getEntityWorld().getTime() : region.time;

                MemoryBundle memory = new MemoryBundle(MemoryBundle.MemoryType.ENTITY_DATA, entity.getUuid(), entity.getEntityWorld().getRegistryKey(), entity.getEntityPos(), key, entry.get());
                RewindEngine.remember(entity.getEntityWorld().getRegistryKey().getValue().toString(), time, memory);

            }

        }

    }
}
