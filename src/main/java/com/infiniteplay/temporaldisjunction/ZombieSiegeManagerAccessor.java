package com.infiniteplay.temporaldisjunction;

import org.jetbrains.annotations.Nullable;

public interface ZombieSiegeManagerAccessor {
    void temporaldisjunction$setCurrentField(@Nullable DisjunctionField field);
    @Nullable DisjunctionField temporaldisjunction$getCurrentField();
}
