package com.infiniteplay.temporaldisjunction;

import net.minecraft.util.math.Vec2f;
import net.minecraft.util.math.Vec3d;

public class EntityLocation {

    private Vec3d posVector;
    private Vec2f rotationVector;

    public Vec3d getPosVector() {
        return posVector;
    }

    public Vec2f getRotationVector() {
        return rotationVector;
    }

    public EntityLocation(Vec3d posVector, Vec2f rotationVector) {
        this.posVector = posVector;
        this.rotationVector = rotationVector;
    }

    public boolean equals(EntityLocation other) {
        return posVector.equals(other.getPosVector()) && rotationVector.equals(other.getRotationVector());
    }
}
