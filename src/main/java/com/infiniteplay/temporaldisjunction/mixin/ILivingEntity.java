package com.infiniteplay.temporaldisjunction.mixin;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(LivingEntity.class)
public interface ILivingEntity {

//    @Invoker("method_30128")
//    void syncEquipments();
    @Accessor("DATA_HEALTH_ID")
    static EntityDataAccessor<Float> getHEALTH() {

        return null;

    }

    @Accessor("SLEEPING_POS_ID")
    static EntityDataAccessor<java.util.Optional<net.minecraft.core.BlockPos>> getSLEEPING_POS() {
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

    @Accessor("hurtTime")
    int temporaldisjunction$getHurtTime();

    @Accessor("hurtTime")
    void temporaldisjunction$setHurtTime(int value);

    @Accessor("lastHurtByMobTimestamp")
    int temporaldisjunction$getLastHurtByMobTimestamp();

    @Accessor("lastHurtByMobTimestamp")
    void temporaldisjunction$setLastHurtByMobTimestamp(int value);

    @Invoker("tickEffects")
    void invokeTickStatusEffects();

}
