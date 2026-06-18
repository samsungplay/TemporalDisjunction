package com.infiniteplay.temporaldisjunction;


import java.util.concurrent.ConcurrentHashMap;

public class SharedRegionClockManager {
    public static final ConcurrentHashMap<Float, SharedRegionClock> clockMap = new ConcurrentHashMap<>();

    public static double averageTickDuration;

    public static void clear() {
        clockMap.clear();
    }


    public static SharedRegionClock getClock(float timeMultiplier) {
        if(timeMultiplier <= 0) {
            return new PlaceholderSharedRegionClock(timeMultiplier);
        }
        return clockMap.computeIfAbsent(timeMultiplier, SharedRegionClock::new);
    }

    public static SharedRegionClock getClock(float timeMultiplier, String accumulatorTag) {
        SharedRegionClock target = getClock(timeMultiplier);
        if (timeMultiplier <= 0) {
            return target;
        }

        for (SharedRegionClock clock : clockMap.values()) {
            if (clock == target) {
                continue;
            }

            Double accumulatedTime = clock.customAccumulators.remove(accumulatorTag);
            if (accumulatedTime != null) {
                target.customAccumulators.merge(accumulatorTag, accumulatedTime, Math::max);
            }
        }

        return target;
    }


    public static void tickAll() {
        for (SharedRegionClock clock : clockMap.values()) {
            clock.tick(TemporalDisjunctionMod.MAX_NANOSECONDS_PER_TICK);
        }
    }
}
