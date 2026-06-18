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
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.UUID;
import java.util.function.Consumer;

@Mixin(targets = "net.minecraft.world.scores.PlayerScores")
public class ScoresMixin implements ScoreboardInfoAccessor {
    @Shadow
    @Final
    private Reference2ObjectOpenHashMap<Objective, Score> scores;

    @Unique
    private String temporaldisjunction$scoreHolderName;

    @Inject(at = @At("HEAD"), method = "getOrCreate", cancellable = true)
    private void onGetOrCreate(Objective objective, Consumer<Score> scoreConsumer, CallbackInfoReturnable<Score> cir) {
        if (temporaldisjunction$scoreHolderName == null) {
            return;
        }

        if (!this.scores.containsKey(objective)) {
            temporaldisjunction$rememberReset(objective);
        }

        cir.setReturnValue(this.scores.computeIfAbsent(objective, objective2 -> {
            Score score = new Score();
            ((ScoreboardInfoAccessor) score).setScoreHolderName(temporaldisjunction$scoreHolderName);
            ((ScoreboardInfoAccessor) score).setObjective(objective);
            ((ScoreboardInfoAccessor) score).setObjectiveMap(this.scores);
            scoreConsumer.accept(score);
            return score;
        }));
    }

    @Unique
    private void temporaldisjunction$rememberReset(Objective objective) {
        Entity entity = temporaldisjunction$resolveEntity(temporaldisjunction$scoreHolderName);
        if (entity == null || entity.level().isClientSide()) {
            return;
        }

        DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(
                entity.position(),
                entity.level().dimension().identifier().toString()
        );
        if (region == null || !region.isRewind) {
            MemoryBundle memory = new MemoryBundle(
                    MemoryBundle.MemoryType.SCOREBOARD_UPDATE,
                    entity.level().dimension(),
                    entity.getType(),
                    entity.getUUID(),
                    "reset",
                    objective.getName()
            );
            RewindEngine.remember(
                    entity.level().dimension().identifier().toString(),
                    region == null ? entity.level().getGameTime() : region.time,
                    memory
            );
        }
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
    }

    @Override
    public void setObjectiveMap(Reference2ObjectOpenHashMap<Objective, Score> objectiveMap) {
    }
}
