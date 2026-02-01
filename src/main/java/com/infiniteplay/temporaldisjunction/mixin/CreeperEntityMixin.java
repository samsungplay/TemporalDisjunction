package com.infiniteplay.temporaldisjunction.mixin;


import com.infiniteplay.temporaldisjunction.DisjunctionField;
import com.infiniteplay.temporaldisjunction.TemporalDisjunctionUnit;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.mob.CreeperEntity;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(CreeperEntity.class)
public abstract class CreeperEntityMixin extends HostileEntity {

    protected CreeperEntityMixin(EntityType<? extends HostileEntity> entityType, World world) {
        super(entityType, world);
    }

    @Inject(at=@At(value="HEAD"), method="explode", cancellable = true)
    private void onExplode(CallbackInfo info) {


        DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(this.getEntityPos(),this.getEntityWorld().getRegistryKey().getValue().toString());

        if(region != null && region.isRewind) {
            info.cancel();
        }

    }
}
