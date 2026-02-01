package com.infiniteplay.temporaldisjunction;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.util.math.Vec3d;

@Environment(EnvType.CLIENT)
public class DisjunctionFieldClient extends DisjunctionField {

    public RenderTickCounter.Dynamic renderTickCounter;

    public int soundTicks;


    public DisjunctionFieldClient(Vec3d lowerBounds, Vec3d upperBounds, float timeMultiplier, String dimension, boolean isClient) {
        super(lowerBounds, upperBounds, timeMultiplier, dimension, isClient);
    }





}
