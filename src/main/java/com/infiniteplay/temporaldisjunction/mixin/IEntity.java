package com.infiniteplay.temporaldisjunction.mixin;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Pose;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import net.minecraft.network.syncher.EntityDataAccessor;

@Mixin(Entity.class)
public interface IEntity {

    @Accessor("DATA_POSE")
    static EntityDataAccessor<Pose> getDATA_POSE() {
        return null;
    }

    @Accessor("DATA_NO_GRAVITY")
    static EntityDataAccessor<Boolean> getDATA_NO_GRAVITY() {
        return null;
    }

    @Accessor("DATA_TICKS_FROZEN")
    static EntityDataAccessor<Integer> getDATA_TICKS_FROZEN() {
        return null;
    }

    @Accessor("removalReason")
    void setRemovalReason(Entity.RemovalReason reason);


}
