package com.infiniteplay.temporaldisjunction;

import org.jetbrains.annotations.Nullable;

public interface EntityEventAccessor {

    void trackEntityEvents(@Nullable DisjunctionField region);
}
