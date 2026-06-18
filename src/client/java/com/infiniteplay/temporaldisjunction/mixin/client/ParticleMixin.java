package com.infiniteplay.temporaldisjunction.mixin.client;

import com.infiniteplay.temporaldisjunction.DisjunctionField;
import com.infiniteplay.temporaldisjunction.TemporalDisjunctionUnitClient;
import net.minecraft.client.particle.Particle;
import net.minecraft.world.phys.Vec3;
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

    @Shadow protected double xd;

    @Shadow protected double zd;

    @Shadow protected double yd;

    @Shadow protected float friction;

    @Shadow protected boolean speedUpWhenYMotionIsBlocked;

    @Shadow protected double yo;

    @Shadow public abstract void move(double dx, double dy, double dz);

    @Shadow protected double xo;

    @Shadow protected double zo;

    @Shadow protected int age;

    @Shadow protected int lifetime;

    @Shadow public abstract void remove();

    @Shadow protected float gravity;

    @Inject(at=@At(value="HEAD"), method="tick", cancellable=true)
    private void onTick(CallbackInfo info) {

        Vec3 pos = new Vec3(this.x, this.y, this.z);

        DisjunctionField region = TemporalDisjunctionUnitClient.getDisjunctionFieldOfClient(pos);

        if(region != null && region.isRewind) {

            this.xo = this.x;
            this.yo = this.y;
            this.zo = this.z;

            if (this.age++ >= this.lifetime) {
                this.remove();
            }
            else {
                // Undo velocity changes that would have happened on ground
                if (this.onGround) {
                    this.xd /= 0.699999988079071;
                    this.zd /= 0.699999988079071;
                }

                // Undo global velocity multiplier
                this.xd /= this.friction;
                this.yd /= this.friction;
                this.zd /= this.friction;

                // Move backward by reversing velocity
                this.move(-this.xd, -this.yd, -this.zd);

                // Undo bounce/boost if ascending and blocked
                if (this.speedUpWhenYMotionIsBlocked && this.y == this.yo) {
                    this.xd /= 1.1;
                    this.zd /= 1.1;
                }

                // Undo gravity
                this.yd += 0.04 * this.gravity;
            }



            info.cancel();
        }

    }
}
