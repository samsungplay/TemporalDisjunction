package com.infiniteplay.temporaldisjunction;

import net.minecraft.entity.data.TrackedData;

public interface LivingEntityAccessor {

    void setRewindDeathTime(int rewindDeathTime);
    int getRewindDeathTime();

    boolean hasTemporalInsulation();

    TrackedData<Boolean> getTemporalInsulationTrackedDataKey();
}
