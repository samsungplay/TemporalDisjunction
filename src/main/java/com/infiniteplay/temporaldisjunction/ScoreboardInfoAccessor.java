package com.infiniteplay.temporaldisjunction;

import it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap;
import net.minecraft.scoreboard.ScoreboardObjective;
import net.minecraft.scoreboard.ScoreboardScore;

public interface ScoreboardInfoAccessor {
    void setScoreHolderName(String scoreHolderName);
    String getScoreHolderName();

    void setObjective(ScoreboardObjective objective);

    void setObjectiveMap(Reference2ObjectOpenHashMap<ScoreboardObjective, ScoreboardScore> objectiveMap);
}
