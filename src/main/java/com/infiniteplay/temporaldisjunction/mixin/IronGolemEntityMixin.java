package com.infiniteplay.temporaldisjunction.mixin;


import com.infiniteplay.temporaldisjunction.DisjunctionField;
import com.infiniteplay.temporaldisjunction.RewindEngine;
import com.infiniteplay.temporaldisjunction.MemoryBundle;
import com.infiniteplay.temporaldisjunction.TemporalDisjunctionUnit;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.passive.IronGolemEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Hand;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(IronGolemEntity.class)
public abstract class IronGolemEntityMixin extends Entity {

    public IronGolemEntityMixin(EntityType<?> type, World world) {
        super(type, world);
    }

    @Inject(at=@At(value="TAIL"), method="tryAttack")
    private void onIronGolemAttack(ServerWorld world, Entity target, CallbackInfoReturnable<Boolean> cir) {
//        TemporalDisjunctionMod.LOGGER.info("entity (golem) swing hand event fired!" + getType());

        String dimension = this.getEntityWorld().getRegistryKey().getValue().toString();


        DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(this.getEntityPos(),dimension);


        if(region == null || !region.isRewind) {

            long time = region == null ? this.getEntityWorld().getTime() : region.time;
            MemoryBundle memory = new MemoryBundle(MemoryBundle.MemoryType.HAND_SWING,this.getUuid(),this.getEntityWorld().getRegistryKey(),this.getEntityPos(),Hand.MAIN_HAND,false);
            ;
            RewindEngine.remember(dimension,time,memory);


        }



    }

}
