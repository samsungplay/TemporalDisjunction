package com.infiniteplay.temporaldisjunction.mixin.client;

import com.infiniteplay.temporaldisjunction.DisjunctionField;
import com.infiniteplay.temporaldisjunction.TemporalDisjunctionUnitClient;
import net.minecraft.client.particle.Particle;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Particle.class)
public abstract class ParticleMixin {
    @Shadow protected double x;

    @Shadow protected double y;

    @Shadow protected double z;

    @Shadow protected boolean onGround;

    @Shadow protected double velocityX;

    @Shadow protected double velocityZ;

    @Shadow protected double velocityY;

    @Shadow protected float velocityMultiplier;

    @Shadow protected boolean ascending;

    @Shadow protected double lastY;

    @Shadow public abstract void move(double dx, double dy, double dz);

    @Shadow protected double lastX;

    @Shadow protected double lastZ;

    @Shadow protected int age;

    @Shadow protected int maxAge;

    @Shadow public abstract void markDead();

    @Shadow protected float gravityStrength;

    @Inject(at=@At(value="HEAD"), method="tick", cancellable=true)
    private void onTick(CallbackInfo info) {

        Vec3d pos = new Vec3d(this.x, this.y, this.z);

        DisjunctionField region = TemporalDisjunctionUnitClient.getDisjunctionFieldOfClient(pos);

        if(region != null && region.isRewind) {

            this.lastX = this.x;
            this.lastY = this.y;
            this.lastZ = this.z;

            if (this.age++ >= this.maxAge) {
                this.markDead();
            }
            else {
                // Undo velocity changes that would have happened on ground
                if (this.onGround) {
                    this.velocityX /= 0.699999988079071;
                    this.velocityZ /= 0.699999988079071;
                }

                // Undo global velocity multiplier
                this.velocityX /= this.velocityMultiplier;
                this.velocityY /= this.velocityMultiplier;
                this.velocityZ /= this.velocityMultiplier;

                // Move backward by reversing velocity
                this.move(-this.velocityX, -this.velocityY, -this.velocityZ);

                // Undo bounce/boost if ascending and blocked
                if (this.ascending && this.y == this.lastY) {
                    this.velocityX /= 1.1;
                    this.velocityZ /= 1.1;
                }

                // Undo gravity
                this.velocityY += 0.04 * this.gravityStrength;
            }



            info.cancel();
        }

    }
}
