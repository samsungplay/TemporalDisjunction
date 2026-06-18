package com.infiniteplay.temporaldisjunction.mixin;

import com.infiniteplay.temporaldisjunction.DisjunctionField;
import com.infiniteplay.temporaldisjunction.MemoryBundle;
import com.infiniteplay.temporaldisjunction.ModStatusEffects;
import com.infiniteplay.temporaldisjunction.RewindEngine;
import com.infiniteplay.temporaldisjunction.StatusEffectInstanceAccessor;
import com.infiniteplay.temporaldisjunction.TemporalDisjunctionUnit;
import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(MobEffectInstance.class)
public abstract class StatusEffectInstanceMixin implements StatusEffectInstanceAccessor {
    @Shadow
    private int duration;

    @Shadow
    public abstract boolean isInfiniteDuration();

    @Shadow
    public abstract Holder<MobEffect> getEffect();

    @Shadow
    @Nullable
    private MobEffectInstance hiddenEffect;

    private LivingEntity entityInstance;
    private long temporaldisjunction$lastRewindDurationStep = Long.MIN_VALUE;

    @Inject(at = @At(value = "HEAD"), method = "update")
    private void onUpgrade(MobEffectInstance that, CallbackInfoReturnable<Boolean> cir) {
        if (entityInstance == null || entityInstance.level().isClientSide()) {
            return;
        }

        MobEffectInstance effect = new MobEffectInstance((MobEffectInstance) (Object) this);
        DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(
                entityInstance.position(),
                entityInstance.level().dimension().identifier().toString()
        );

        if (region == null || !region.isRewind) {
            long time = region == null ? entityInstance.level().getGameTime() : region.time;
            MemoryBundle memory = new MemoryBundle(
                    MemoryBundle.MemoryType.STATUS_EFFECT_UPDATE,
                    entityInstance.level().dimension(),
                    entityInstance.getUUID(),
                    entityInstance.position(),
                    "upgrade",
                    effect
            );
            RewindEngine.remember(entityInstance.level().dimension().identifier().toString(), time, memory);
        }
    }

    @Inject(at = @At(value = "HEAD"), method = "onEffectStarted", cancellable = true)
    private void onEffectStarted(LivingEntity entity, CallbackInfo info) {
        DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(
                entity.position(),
                entity.level().dimension().identifier().toString()
        );
        if (region != null && region.isRewind && !TemporalDisjunctionUnit.isEntityImmune(entity)) {
            info.cancel();
        }
    }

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
        if (this.getEffect().equals(ModStatusEffects.TEMPORAL_INSULATION)) {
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
