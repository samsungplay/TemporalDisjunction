package com.infiniteplay.temporaldisjunction.mixin;

import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(Entity.class)
public interface IEntity {

    @Accessor
    void setRemovalReason(Entity.RemovalReason reason);


}
