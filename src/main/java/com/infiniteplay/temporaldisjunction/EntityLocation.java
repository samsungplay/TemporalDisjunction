package com.infiniteplay.temporaldisjunction;

import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;

public class EntityLocation {

    private Vec3 posVector;
    private Vec2 rotationVector;

    public Vec3 getPosVector() {
        return posVector;
    }

    public Vec2 getRotationVector() {
        return rotationVector;
    }

    public EntityLocation(Vec3 posVector, Vec2 rotationVector) {
        this.posVector = posVector;
        this.rotationVector = rotationVector;
    }

    public boolean equals(EntityLocation other) {
        return posVector.equals(other.getPosVector()) && rotationVector.equals(other.getRotationVector());
    }
}
