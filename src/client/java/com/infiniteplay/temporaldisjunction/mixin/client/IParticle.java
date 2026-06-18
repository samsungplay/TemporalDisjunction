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

    @Accessor("xd")
    double getVelocityX();

    @Accessor("yd")
    double getVelocityY()
;

    @Accessor("zd")
    double getVelocityZ();

    @Accessor("gravity")
    float getGravityStrength();

    @Accessor("friction")
    float getVelocityMultiplier();

    @Accessor("speedUpWhenYMotionIsBlocked")
    boolean isAscending();
}
