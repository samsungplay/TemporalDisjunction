package com.infiniteplay.temporaldisjunction.mixin;

import com.infiniteplay.temporaldisjunction.DisjunctionField;
import com.infiniteplay.temporaldisjunction.MemoryBundle;
import com.infiniteplay.temporaldisjunction.RewindEngine;
import com.infiniteplay.temporaldisjunction.TemporalDisjunctionUnit;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(IronGolem.class)
public abstract class IronGolemEntityMixin extends Entity {

    public IronGolemEntityMixin(EntityType<?> type, Level world) {
        super(type, world);
    }

    @Inject(at = @At(value = "TAIL"), method = "doHurtTarget")
    private void onIronGolemAttack(ServerLevel world, Entity target, CallbackInfoReturnable<Boolean> cir) {
//        TemporalDisjunctionMod.LOGGER.info("entity (golem) swing hand event fired!" + getType());

        String dimension = this.level().dimension().identifier().toString();
        DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(this.position(), dimension);

        if (region == null || !region.isRewind) {
            long time = region == null ? this.level().getGameTime() : region.time;
            MemoryBundle memory = new MemoryBundle(
                    MemoryBundle.MemoryType.HAND_SWING,
                    this.getUUID(),
                    this.level().dimension(),
                    this.position(),
                    InteractionHand.MAIN_HAND,
                    false
            );
            RewindEngine.remember(dimension, time, memory);
        }
    }
}
