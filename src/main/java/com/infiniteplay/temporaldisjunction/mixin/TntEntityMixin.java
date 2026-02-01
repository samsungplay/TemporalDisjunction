package com.infiniteplay.temporaldisjunction.mixin;

import com.infiniteplay.temporaldisjunction.TemporalDisjunctionUnit;
import com.infiniteplay.temporaldisjunction.DisjunctionField;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.TntEntity;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(TntEntity.class)
public abstract class TntEntityMixin extends Entity {
    public TntEntityMixin(EntityType<?> type, World world) {
        super(type, world);
    }

    @Inject(at=@At(value="HEAD"), method="explode", cancellable = true)
    private void onExplode(CallbackInfo info) {


        DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(this.getEntityPos(),this.getEntityWorld().getRegistryKey().getValue().toString());

        if(region != null && region.isRewind) {
            info.cancel();
        }

    }
}
