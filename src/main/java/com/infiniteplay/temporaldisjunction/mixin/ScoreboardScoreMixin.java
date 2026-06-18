package com.infiniteplay.temporaldisjunction.mixin;

import com.infiniteplay.temporaldisjunction.DisjunctionField;
import com.infiniteplay.temporaldisjunction.MemoryBundle;
import com.infiniteplay.temporaldisjunction.RewindEngine;
import com.infiniteplay.temporaldisjunction.ScoreboardInfoAccessor;
import com.infiniteplay.temporaldisjunction.TemporalDisjunctionMod;
import com.infiniteplay.temporaldisjunction.TemporalDisjunctionUnit;
import it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.Score;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.UUID;

@Mixin(Score.class)
public class ScoreboardScoreMixin implements ScoreboardInfoAccessor {
    @Shadow
    private int value;

    @Unique
    private String temporaldisjunction$scoreHolderName;

    @Unique
    private Objective temporaldisjunction$objective;

    @Unique
    private Reference2ObjectOpenHashMap<Objective, Score> temporaldisjunction$objectiveMap;

    @Inject(at = @At("HEAD"), method = "value(I)V")
    private void onSetScore(int score, CallbackInfo info) {
        if (temporaldisjunction$scoreHolderName == null || temporaldisjunction$objective == null) {
            return;
        }

        Entity entity = temporaldisjunction$resolveEntity(temporaldisjunction$scoreHolderName);
        if (entity == null || entity.level().isClientSide()) {
            return;
        }

        DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(
                entity.position(),
                entity.level().dimension().identifier().toString()
        );
        if (region == null || !region.isRewind) {
            int previousScore = temporaldisjunction$previousScore();
            MemoryBundle memory = new MemoryBundle(
                    MemoryBundle.MemoryType.SCOREBOARD_UPDATE,
                    entity.level().dimension(),
                    entity.getType(),
                    entity.getUUID(),
                    "set",
                    temporaldisjunction$objective.getName(),
                    previousScore
            );

            RewindEngine.remember(
                    entity.level().dimension().identifier().toString(),
                    region == null ? entity.level().getGameTime() : region.time,
                    memory
            );
        }
    }

    @Unique
    private int temporaldisjunction$previousScore() {
        if (temporaldisjunction$objectiveMap == null) {
            return value;
        }
        Score previous = temporaldisjunction$objectiveMap.get(temporaldisjunction$objective);
        return previous == null ? 0 : previous.value();
    }

    @Unique
    private Entity temporaldisjunction$resolveEntity(String scoreHolderName) {
        MinecraftServer server = TemporalDisjunctionMod.instance.serverInstance;
        if (server == null) {
            return null;
        }

        UUID uuid = temporaldisjunction$tryParseUuid(scoreHolderName);
        return uuid != null ? TemporalDisjunctionMod.getEntity(uuid) : server.getPlayerList().getPlayer(scoreHolderName);
    }

    @Unique
    private UUID temporaldisjunction$tryParseUuid(String value) {
        try {
            return UUID.fromString(value);
        } catch (IllegalArgumentException ignored) {
            return null;
        }
    }

    @Override
    public void setScoreHolderName(String scoreHolderName) {
        this.temporaldisjunction$scoreHolderName = scoreHolderName;
    }


    @Override
    public void setObjective(Objective objective) {
        this.temporaldisjunction$objective = objective;
    }

    @Override
    public void setObjectiveMap(Reference2ObjectOpenHashMap<Objective, Score> objectiveMap) {
        this.temporaldisjunction$objectiveMap = objectiveMap;
    }
}
