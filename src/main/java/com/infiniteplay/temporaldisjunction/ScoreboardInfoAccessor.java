package com.infiniteplay.temporaldisjunction;

import it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.Score;

public interface ScoreboardInfoAccessor {
    void setScoreHolderName(String scoreHolderName);

    void setObjective(Objective objective);

    void setObjectiveMap(Reference2ObjectOpenHashMap<Objective, Score> objectiveMap);
}
