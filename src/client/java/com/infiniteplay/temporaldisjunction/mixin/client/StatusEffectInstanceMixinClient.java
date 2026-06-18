package com.infiniteplay.temporaldisjunction.mixin.client;

import com.infiniteplay.temporaldisjunction.*;
import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(MobEffectInstance.class)
public abstract class StatusEffectInstanceMixinClient implements StatusEffectInstanceAccessor {

    @Shadow
    private int duration;



    @Shadow
    public abstract Holder<MobEffect> getEffect();

    @Shadow
    public abstract int hashCode();

    @Shadow
    public abstract boolean isInfiniteDuration();

    @Shadow
    @Nullable
    private MobEffectInstance hiddenEffect;

    private LivingEntity entityInstance;
    private long temporaldisjunction$lastRewindDurationStep = Long.MIN_VALUE;

    @Override
    public void setEntityInstance(LivingEntity entity) {
        entityInstance = entity;
    }

    @Override
    public void setDuration(int duration) {
        this.duration = duration;
    }

    @Override
    public void rewindDuration(long rewindStep) {
        if (this.getEffect() == ModStatusEffects.TEMPORAL_INSULATION) {
            return;
        }

        if (this.temporaldisjunction$lastRewindDurationStep == rewindStep) {
            return;
        }

        this.temporaldisjunction$lastRewindDurationStep = rewindStep;

        if (this.hiddenEffect != null) {
            ((StatusEffectInstanceAccessor) this.hiddenEffect).rewindDuration(rewindStep);
        }

        if (!this.isInfiniteDuration()) {
            this.duration = duration + 1;
        }
    }
}
