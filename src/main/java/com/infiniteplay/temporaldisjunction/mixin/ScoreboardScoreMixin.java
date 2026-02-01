package com.infiniteplay.temporaldisjunction.mixin;

import com.infiniteplay.temporaldisjunction.*;
import it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap;
import net.minecraft.entity.Entity;
import net.minecraft.scoreboard.ScoreboardObjective;
import net.minecraft.scoreboard.ScoreboardScore;
import net.minecraft.server.MinecraftServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.UUID;

@Mixin(ScoreboardScore.class)
public class ScoreboardScoreMixin implements ScoreboardInfoAccessor {

    @Shadow private int score;

    @Unique
    private String scoreHolderName;


    @Inject(at=@At(value="HEAD"), method="setScore")
    private void onSetScore(int score, CallbackInfo info) {
        if(scoreHolderName != null) {

            if (TemporalDisjunctionMod.instance.serverInstance != null) {
                MinecraftServer server = TemporalDisjunctionMod.instance.serverInstance;
                Entity entity = scoreHolderName.length() == UUID.randomUUID().toString().length() ?
                        TemporalDisjunctionMod.getEntity(UUID.fromString(scoreHolderName)) : server.getPlayerManager().getPlayer(scoreHolderName);
                if(entity != null && !entity.getEntityWorld().isClient()) {
                    DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(entity.getEntityPos(), entity.getEntityWorld().getRegistryKey().getValue().toString());

                    if (region == null || !region.isRewind) {
                        int prevScore = objectiveMap.containsKey(objective) ? objectiveMap.get(objective).getScore() : 0;
                        MemoryBundle memory = new MemoryBundle(MemoryBundle.MemoryType.SCOREBOARD_UPDATE, entity.getEntityWorld().getRegistryKey(), entity.getType(), entity.getUuid(), "set", objective.getName(), prevScore);

                        RewindEngine.remember(entity.getEntityWorld().getRegistryKey().getValue().toString(), region == null ? entity.getEntityWorld().getTime() : region.time, memory);
                    }
                }


            }
        }


    }

    @Override
    public void setScoreHolderName(String scoreHolderName) {

        this.scoreHolderName = scoreHolderName;

    }

    @Override
    public String getScoreHolderName() {
        return scoreHolderName;
    }

    @Unique
    private ScoreboardObjective objective;

    @Unique
    private Reference2ObjectOpenHashMap<ScoreboardObjective, ScoreboardScore> objectiveMap;

    @Override
    public void setObjective(ScoreboardObjective objective) {
        this.objective = objective;
    }

    @Override
    public void setObjectiveMap(Reference2ObjectOpenHashMap<ScoreboardObjective, ScoreboardScore> objectiveMap) {
        this.objectiveMap = objectiveMap;
    }

}
