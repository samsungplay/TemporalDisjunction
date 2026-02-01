package com.infiniteplay.temporaldisjunction.mixin;

import com.infiniteplay.temporaldisjunction.TemporalDisjunctionUnit;
import com.infiniteplay.temporaldisjunction.DisjunctionField;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.ExperienceOrbEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ExperienceOrbEntity.class)
public abstract class ExperienceOrbEntityMixin extends Entity  {

    public ExperienceOrbEntityMixin(EntityType<?> type, World world) {
        super(type, world);
    }

    @Inject(at=@At(value="HEAD"), method="onPlayerCollision", cancellable = true)
    private void onTick(PlayerEntity player, CallbackInfo info) {

        DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(this.getEntityPos(),this.getEntityWorld().getRegistryKey().getValue().toString())
;

        if(region != null && region.isRewind) {
            info.cancel();
        }


    }

}
