package com.infiniteplay.temporaldisjunction;

import net.minecraft.world.entity.LivingEntity;

public final class BrainActivityContext {
    private static final ThreadLocal<LivingEntity> CURRENT = new ThreadLocal<>();

    private BrainActivityContext() {
    }

    public static void set(LivingEntity entity) {
        CURRENT.set(entity);
    }

    public static LivingEntity get() {
        return CURRENT.get();
    }

    public static void clear() {
        CURRENT.remove();
    }
}
