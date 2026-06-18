package com.infiniteplay.temporaldisjunction.mixin.client;

import com.infiniteplay.temporaldisjunction.DisjunctionField;
import com.infiniteplay.temporaldisjunction.LivingEntityAccessor;
import com.infiniteplay.temporaldisjunction.ModStatusEffects;
import com.infiniteplay.temporaldisjunction.TemporalDisjunctionMod;
import com.infiniteplay.temporaldisjunction.TemporalDisjunctionUnitClient;
import com.infiniteplay.temporaldisjunction.StatusEffectInstanceAccessor;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntity.class)
public abstract class LivingEntityMixinClient {
    @ModifyExpressionValue(
            method = "tickEffects",
            at = @At(
                    value = "INVOKE",
                    target = "Ljava/util/Map;get(Ljava/lang/Object;)Ljava/lang/Object;"
            )
    )
    private Object temporaldisjunction$attachEffectOwnerOnGet(Object original) {
        if (original != null) {
            ((StatusEffectInstanceAccessor) original).setEntityInstance((LivingEntity) (Object) this);
        }
        return original;
    }

    @ModifyExpressionValue(
            method = "tickEffects",
            at = @At(
                    value = "INVOKE",
                    target = "Ljava/util/Iterator;next()Ljava/lang/Object;",
                    ordinal = 1
            )
    )
    private Object temporaldisjunction$attachEffectOwnerOnIterate(Object original) {
        if (original != null) {
            ((StatusEffectInstanceAccessor) original).setEntityInstance((LivingEntity) (Object) this);
        }
        return original;
    }

    @Inject(method = "tickEffects", at = @At("HEAD"), cancellable = true)
    private void temporaldisjunction$gateClientTickEffects(CallbackInfo ci) {
        LivingEntity entity = (LivingEntity) (Object) this;
        if (!entity.level().isClientSide()) {
            return;
        }

        if (entity instanceof Player player && TemporalDisjunctionUnitClient.isPlayerImmune(player)) {
            if (TemporalDisjunctionMod.currentRenderK >= TemporalDisjunctionMod.i) {
                ci.cancel();
            }
            return;
        }

        if (!(entity instanceof Player) && TemporalDisjunctionUnitClient.isEntityImmune((Entity) (Object) this)) {
            if (TemporalDisjunctionMod.currentRenderK >= TemporalDisjunctionMod.i) {
                ci.cancel();
            }
            return;
        }

        boolean shouldAdvanceThisTick = TemporalDisjunctionUnitClient.shouldTickClient(
                TemporalDisjunctionMod.currentRenderK,
                entity.position()
        );
        if (!shouldAdvanceThisTick) {
            ci.cancel();
            return;
        }

        DisjunctionField region = TemporalDisjunctionUnitClient.getDisjunctionFieldOfClient(entity.position());
        if (region != null && region.isRewind) {
            ((LivingEntityAccessor) entity).rewindStatusEffectDurations(region.time);
            ci.cancel();
        }
    }
}
