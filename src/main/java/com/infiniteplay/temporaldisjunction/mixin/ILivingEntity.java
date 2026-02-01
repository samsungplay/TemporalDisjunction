package com.infiniteplay.temporaldisjunction.mixin;

import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.data.TrackedData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(LivingEntity.class)
public interface ILivingEntity {

//    @Invoker("method_30128")
//    void syncEquipments();
    @Accessor
    static TrackedData<Float> getHEALTH() {

        return null;

    }

    @Accessor("deathTime")
    int getDeathTime();

    @Accessor("deathTime")
    void setDeathTime(int value);

    @Accessor("dead")
    boolean getDead();

    @Accessor("dead")
    void setDead(boolean value);

    @Invoker("tickStatusEffects")
    void invokeTickStatusEffects();

}
