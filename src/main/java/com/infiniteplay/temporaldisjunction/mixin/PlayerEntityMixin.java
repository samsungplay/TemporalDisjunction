package com.infiniteplay.temporaldisjunction.mixin;

import com.infiniteplay.temporaldisjunction.DisjunctionField;
import com.infiniteplay.temporaldisjunction.TemporalDisjunctionUnit;
import net.minecraft.world.attribute.BedRule;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(Player.class)
public abstract class PlayerEntityMixin extends LivingEntity {
    protected PlayerEntityMixin(EntityType<? extends LivingEntity> entityType, Level level) {
        super(entityType, level);
    }

    @Redirect(
            method = "tick",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/attribute/BedRule;canSleep(Lnet/minecraft/world/level/Level;)Z"
            )
    )
    private boolean modifyCanSleepDuringTick(BedRule bedRule, Level level) {
        BedRule.Rule rule = bedRule.canSleep();
        if (rule == BedRule.Rule.ALWAYS) {
            return true;
        }
        if (rule == BedRule.Rule.NEVER) {
            return false;
        }

        DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(
                this.position(),
                level.dimension().identifier().toString()
        );
        if (region == null) {
            return rule.test(level);
        }
        if (level.dimensionType().hasFixedTime()) {
            return false;
        }
        if (region.isThundering(level.dimensionType())) {
            return true;
        }
        return !region.isDay(level.dimensionType());
    }
}
