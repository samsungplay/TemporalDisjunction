package com.infiniteplay.temporaldisjunction.mixin.client;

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

@Mixin(StatusEffectInstance.class)
public abstract class StatusEffectInstanceMixinClient implements StatusEffectInstanceAccessor {

    @Shadow
    private int duration;

    @Shadow
    public abstract boolean isInfinite();

    @Shadow
    public abstract RegistryEntry<StatusEffect> getEffectType();

    @Shadow
    public abstract int hashCode();

    private LivingEntity entityInstance;

    @Override
    public void setEntityInstance(LivingEntity entity) {
        entityInstance = entity;
    }


    @Inject(at = @At(value = "HEAD"), method = "updateDuration", cancellable = true)
    private void onUpdateDurationStart(CallbackInfo info) {

        if (this.getEffectType() == ModStatusEffects.TEMPORAL_INSULATION) {
            return;
        }
        if (entityInstance != null) {

            DisjunctionField region =
                    TemporalDisjunctionUnitClient.getDisjunctionFieldOfClient(entityInstance.getEntityPos());
            if (region != null && region.isRewind && !this.isInfinite()) {
                this.duration = duration + 1;

                info.cancel();
            }

        }
    }
}
