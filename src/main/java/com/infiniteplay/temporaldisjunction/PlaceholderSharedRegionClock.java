package com.infiniteplay.temporaldisjunction;

public class PlaceholderSharedRegionClock extends SharedRegionClock{
    public PlaceholderSharedRegionClock(float timeMultiplier) {
        super(timeMultiplier);
    }

    @Override
    public boolean tryConsume(String tag, long requiredNanos) {
        return false;
    }

    @Override
    public boolean shouldRun() {
        return false;
    }
}
