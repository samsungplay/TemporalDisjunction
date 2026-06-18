package com.infiniteplay.temporaldisjunction;

import net.minecraft.world.entity.LivingEntity;

public interface StatusEffectInstanceAccessor {
    void setEntityInstance(LivingEntity entity);

    void setDuration(int duration);

    void rewindDuration(long rewindStep);
}
