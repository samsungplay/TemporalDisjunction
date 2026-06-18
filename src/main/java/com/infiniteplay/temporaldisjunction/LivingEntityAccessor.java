package com.infiniteplay.temporaldisjunction;

import net.minecraft.network.syncher.EntityDataAccessor;

public interface LivingEntityAccessor {

    void setRewindDeathTime(int rewindDeathTime);
    int getRewindDeathTime();

    void setRewindReviveTicks(int rewindReviveTicks);
    int getRewindReviveTicks();

    void rewindStatusEffectDurations(long rewindStep);

    boolean hasTemporalInsulation();

    EntityDataAccessor<Boolean> getTemporalInsulationTrackedDataKey();
}
