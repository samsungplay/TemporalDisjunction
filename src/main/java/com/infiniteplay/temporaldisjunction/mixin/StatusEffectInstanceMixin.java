package com.infiniteplay.temporaldisjunction.mixin;

import com.infiniteplay.temporaldisjunction.*;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.registry.entry.RegistryEntry;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(StatusEffectInstance.class)
public abstract class StatusEffectInstanceMixin implements StatusEffectInstanceAccessor {
    @Shadow
    private int duration;

    @Shadow
    public abstract boolean isInfinite();

    @Shadow
    public abstract RegistryEntry<StatusEffect> getEffectType();

    @Shadow
    public abstract int hashCode();

    private LivingEntity entityInstance;


    @Inject(at = @At(value = "HEAD"), method = "upgrade")
    private void onUpgrade(StatusEffectInstance that, CallbackInfoReturnable<Boolean> cir) {
        if (entityInstance != null) {

            if (!entityInstance.getEntityWorld().isClient()) {
                StatusEffectInstance effect = new StatusEffectInstance((StatusEffectInstance) (Object) this);
                DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(entityInstance.getEntityPos(), entityInstance.getEntityWorld().getRegistryKey().getValue().toString());

                if (region == null || !region.isRewind) {
                    long time = region == null ? entityInstance.getEntityWorld().getTime() : region.time;
                    MemoryBundle memory = new MemoryBundle(MemoryBundle.MemoryType.STATUS_EFFECT_UPDATE, entityInstance.getEntityWorld().getRegistryKey(), entityInstance.getUuid(), entityInstance.getEntityPos(), "upgrade", effect);
                    RewindEngine.remember(entityInstance.getEntityWorld().getRegistryKey().getValue().toString(), time, memory);
                }

            }

        }
    }

    @Inject(at = @At(value = "HEAD"), method = "onApplied", cancellable = true)
    private void onApplyUpdateEffect(LivingEntity entity, CallbackInfo info) {
        DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(entity.getEntityPos(), entity.getEntityWorld().getRegistryKey().getValue().toString());
        if (region != null && region.isRewind && (!TemporalDisjunctionUnit.isEntityImmune(entityInstance))) {
            info.cancel();
        }
    }

    @Override
    public void setEntityInstance(LivingEntity entity) {
        entityInstance = entity;
    }


    @Inject(at = @At(value = "HEAD"), method = "updateDuration", cancellable = true)
    private void onUpdateDurationStart(CallbackInfo info) {

        if (this.getEffectType() == ModStatusEffects.TEMPORAL_INSULATION) {
            return;
        }
        if (entityInstance != null && !entityInstance.getEntityWorld().isClient()) {


            DisjunctionField region =
                    TemporalDisjunctionUnit.getDisjunctionFieldOf(entityInstance.getEntityPos(), entityInstance.getEntityWorld().getRegistryKey().getValue().toString());
            if (region != null && region.isRewind && !this.isInfinite()) {
                this.duration = duration + 1;

                info.cancel();
            }

        }
    }

}
