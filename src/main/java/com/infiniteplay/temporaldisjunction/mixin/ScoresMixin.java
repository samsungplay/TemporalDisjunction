package com.infiniteplay.temporaldisjunction.mixin;

import com.infiniteplay.temporaldisjunction.*;
import it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap;
import net.minecraft.entity.Entity;
import net.minecraft.scoreboard.ScoreboardObjective;
import net.minecraft.scoreboard.ScoreboardScore;
import net.minecraft.scoreboard.Scores;
import net.minecraft.server.MinecraftServer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.UUID;
import java.util.function.Consumer;

@Mixin(Scores.class)
public class ScoresMixin implements ScoreboardInfoAccessor {


    @Shadow @Final private Reference2ObjectOpenHashMap<ScoreboardObjective, ScoreboardScore> scores;
    @Unique
    private String scoreHolderName;

    @Inject(at=@At(value="HEAD"), method="getOrCreate", cancellable = true)
    private void onGetOrCreate(ScoreboardObjective objective, Consumer<ScoreboardScore> scoreConsumer, CallbackInfoReturnable<ScoreboardScore> cir) {
       if(scoreHolderName != null) {
           if(!this.scores.containsKey(objective)) {

               if (TemporalDisjunctionMod.instance.serverInstance != null) {
                   MinecraftServer server = TemporalDisjunctionMod.instance.serverInstance;
                   Entity entity = scoreHolderName.length() == UUID.randomUUID().toString().length() ?
                           TemporalDisjunctionMod.getEntity(UUID.fromString(scoreHolderName)) : server.getPlayerManager().getPlayer(scoreHolderName);
                   if(entity != null && !entity.getEntityWorld().isClient()) {
                       DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(entity.getEntityPos(), entity.getEntityWorld().getRegistryKey().getValue().toString());

                       if (region == null || !region.isRewind) {
                           MemoryBundle memory = new MemoryBundle(MemoryBundle.MemoryType.SCOREBOARD_UPDATE, entity.getEntityWorld().getRegistryKey(), entity.getType(), entity.getUuid(), "reset", objective.getName());
                           RewindEngine.remember(entity.getEntityWorld().getRegistryKey().getValue().toString(), region == null ? entity.getEntityWorld().getTime() : region.time, memory);
                       }
                   }


               }
           }
           cir.setReturnValue(this.scores.computeIfAbsent(objective, (objective2) -> {
               ScoreboardScore scoreboardScore = new ScoreboardScore();
               ((ScoreboardInfoAccessor) scoreboardScore).setScoreHolderName(scoreHolderName);
               ((ScoreboardInfoAccessor) scoreboardScore).setObjective(objective);
               ((ScoreboardInfoAccessor) scoreboardScore).setObjectiveMap(this.scores);
               scoreConsumer.accept(scoreboardScore);
               return scoreboardScore;
           }));
       }
    }

    @Override
    public void setScoreHolderName(String scoreHolderName) {
        this.scoreHolderName  = scoreHolderName;
    }

    @Override
    public String getScoreHolderName() {
        return scoreHolderName;
    }

    @Override
    public void setObjective(ScoreboardObjective objective) {

    }

    @Override
    public void setObjectiveMap(Reference2ObjectOpenHashMap<ScoreboardObjective, ScoreboardScore> objectiveMap) {

    }
}
