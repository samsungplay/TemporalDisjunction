package com.infiniteplay.temporaldisjunction.mixin.client;

import net.minecraft.client.particle.Particle;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(Particle.class)
public interface IParticle {
    @Accessor("x")
    double getX();

    @Accessor("y")
    double getY();

    @Accessor("z")
    double getZ();

    @Accessor("velocityX")
    double getVelocityX();

    @Accessor("velocityY")
    double getVelocityY()
;

    @Accessor("velocityZ")
    double getVelocityZ();

    @Accessor("gravityStrength")
    float getGravityStrength();

    @Accessor("velocityMultiplier")
    float getVelocityMultiplier();

    @Accessor("ascending")
    boolean isAscending();
}
