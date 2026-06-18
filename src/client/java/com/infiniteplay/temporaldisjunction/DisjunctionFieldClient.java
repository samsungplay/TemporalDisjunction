package com.infiniteplay.temporaldisjunction;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.DeltaTracker;
import net.minecraft.world.phys.Vec3;

@Environment(EnvType.CLIENT)
public class DisjunctionFieldClient extends DisjunctionField {

    public DeltaTracker.Timer renderTickCounter;

    public double clientTickAccumulator;

    public long syncedTimeOfDay;

    public long clockSyncMillis;

    public int soundTicks;


    public DisjunctionFieldClient(Vec3 lowerBounds, Vec3 upperBounds, float timeMultiplier, String dimension, boolean isClient) {
        super(lowerBounds, upperBounds, timeMultiplier, dimension, isClient);
    }





}
