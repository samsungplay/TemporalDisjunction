package com.infiniteplay.temporaldisjunction;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class SharedRegionClock {
    protected final float timeMultiplier;

    private double accumulatedSimulatedTime = 0;
    private boolean shouldRunThisTick = false;
    public final Map<String, Double> customAccumulators = new ConcurrentHashMap<>();

    public SharedRegionClock(float timeMultiplier) {
        this.timeMultiplier = timeMultiplier;
    }

    public void tick(long maxNanosPerTick) {
        accumulatedSimulatedTime += timeMultiplier * maxNanosPerTick;

        if (accumulatedSimulatedTime >= 50_000_000) {
            accumulatedSimulatedTime -= 50_000_000;
            shouldRunThisTick = true;
        } else {
            shouldRunThisTick = false;
        }

        for (String tag : customAccumulators.keySet()) {
            customAccumulators.put(tag, customAccumulators.get(tag) + timeMultiplier * maxNanosPerTick);
        }


    }

    public void removeCustomAccumulator(String tag) {
        customAccumulators.remove(tag);
    }


    public boolean tryConsume(String tag, long requiredNanos) {
        customAccumulators.putIfAbsent(tag, 0.0);
        double current = customAccumulators.get(tag);
        if (current >= requiredNanos) {
            customAccumulators.put(tag, current % requiredNanos);
            return true;
        }

        return false;
    }

    public boolean shouldRun() {
        return shouldRunThisTick;
    }
}
