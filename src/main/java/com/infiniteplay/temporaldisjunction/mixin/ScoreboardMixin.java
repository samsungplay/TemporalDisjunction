package com.infiniteplay.temporaldisjunction.mixin;

import com.infiniteplay.temporaldisjunction.*;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import net.minecraft.entity.Entity;
import net.minecraft.scoreboard.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Map;
import java.util.UUID;

@Mixin(Scoreboard.class)
public class ScoreboardMixin {


    @Shadow
    @Final
    private Map<String, Scores> scores;

    @Inject(at = @At(value = "HEAD"), method = "addScoreHolderToTeam")
    private void onAddPlayerToTeam(String playerName, Team team, CallbackInfoReturnable<Boolean> info) {
        if (TemporalDisjunctionMod.instance.serverInstance != null) {
            MinecraftServer server = TemporalDisjunctionMod.instance.serverInstance;
            if (playerName.length() == UUID.randomUUID().toString().length()) {
                Entity entity = TemporalDisjunctionMod.getEntity(UUID.fromString(playerName));

                if (entity != null && !entity.getEntityWorld().isClient()) {
                    DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(entity.getEntityPos(), entity.getEntityWorld().getRegistryKey().getValue().toString());

                    if (region == null || !region.isRewind) {
                        MemoryBundle memory = new MemoryBundle(MemoryBundle.MemoryType.TEAM_UPDATE, entity.getEntityWorld().getRegistryKey(), entity.getUuid(), entity.getEntityPos(), playerName, "join", team);
                        RewindEngine.remember(entity.getEntityWorld().getRegistryKey().getValue().toString(), region == null ? entity.getEntityWorld().getTime() : region.time, memory);
                    }

                }
            } else {
                ServerPlayerEntity entity = server.getPlayerManager().getPlayer(playerName);

                if (entity != null && !entity.getEntityWorld().isClient()) {
                    DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(entity.getEntityPos(), entity.getEntityWorld().getRegistryKey().getValue().toString());

                    if (region == null || region.isRewind) {

                        TemporalDisjunctionMod.log("player joined " + team.getName());

                        MemoryBundle memory = new MemoryBundle(MemoryBundle.MemoryType.TEAM_UPDATE, entity.getEntityWorld().getRegistryKey(), entity.getUuid(), entity.getEntityPos(), playerName, "join", team);
                        RewindEngine.remember(entity.getEntityWorld().getRegistryKey().getValue().toString(), region == null ? entity.getEntityWorld().getTime() : region.time, memory);


                    }
                }
            }
        }
    }



    @Inject(at = @At(value = "HEAD"), method = "removeScoreHolderFromTeam")
    private void onLeaveTeam(String playerName, Team team, CallbackInfo info) {
        if (TemporalDisjunctionMod.instance.serverInstance != null) {
            MinecraftServer server = TemporalDisjunctionMod.instance.serverInstance;
            if (playerName.length() == UUID.randomUUID().toString().length()) {
                Entity entity = TemporalDisjunctionMod.getEntity(UUID.fromString(playerName));

                if (entity != null && !entity.getEntityWorld().isClient()) {
                    DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(entity.getEntityPos(), entity.getEntityWorld().getRegistryKey().getValue().toString());

                    if (region == null || !region.isRewind) {
                        MemoryBundle memory = new MemoryBundle(MemoryBundle.MemoryType.TEAM_UPDATE, entity.getEntityWorld().getRegistryKey(), entity.getUuid(), entity.getEntityPos(), playerName, "leave", team);
                        RewindEngine.remember(entity.getEntityWorld().getRegistryKey().getValue().toString(), region == null ? entity.getEntityWorld().getTime() : region.time, memory);
                    }

                }
            } else {
                ServerPlayerEntity entity = server.getPlayerManager().getPlayer(playerName);

                if (entity != null && !entity.getEntityWorld().isClient()) {
                    DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(entity.getEntityPos(), entity.getEntityWorld().getRegistryKey().getValue().toString());

                    if (region == null || region.isRewind) {

                        TemporalDisjunctionMod.log("player left " + team.getName());

                        MemoryBundle memory = new MemoryBundle(MemoryBundle.MemoryType.TEAM_UPDATE, entity.getEntityWorld().getRegistryKey(), entity.getUuid(), entity.getEntityPos(), playerName, "leave", team);
                        RewindEngine.remember(entity.getEntityWorld().getRegistryKey().getValue().toString(), region == null ? entity.getEntityWorld().getTime() : region.time, memory);


                    }
                }
            }
        }

    }




    @Inject(at = @At(value = "HEAD"), method = "getScores", cancellable = true)
    private void onGetScores(String scoreHolderName, CallbackInfoReturnable<Scores> info) {
        if ((Object) this instanceof ServerScoreboard) {

            info.setReturnValue(
                    this.scores.computeIfAbsent(scoreHolderName, (name) -> {
                        Scores scores = new Scores();
                        ((ScoreboardInfoAccessor) scores).setScoreHolderName(scoreHolderName);
                        return scores;
                    })
            );
        }
    }

    @Inject(at = @At(value = "HEAD"), method = "removeScores")
    private void onResetScores(ScoreHolder scoreHolder, CallbackInfo ci) {


        if ((Object) this instanceof ServerScoreboard && TemporalDisjunctionMod.instance.serverInstance != null) {
            Scores scores = this.scores.get(scoreHolder.getNameForScoreboard());
            if (scores == null) {
                return;
            }

            Entity entity = scoreHolder.getNameForScoreboard().length() == UUID.randomUUID().toString().length() ?
                    TemporalDisjunctionMod.getEntity(UUID.fromString(scoreHolder.getNameForScoreboard())) : TemporalDisjunctionMod.instance.serverInstance.getPlayerManager().getPlayer(
                    scoreHolder.getNameForScoreboard()
            );
            if (entity != null && !entity.getEntityWorld().isClient()) {
                DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(entity.getEntityPos(), entity.getEntityWorld().getRegistryKey().getValue().toString());

                if (region == null || !region.isRewind) {
                    Object2IntMap<ScoreboardObjective> localScores = scores.getScoresAsIntMap();
                    for (ScoreboardObjective objective : localScores.keySet()) {
                        MemoryBundle memory = new MemoryBundle(MemoryBundle.MemoryType.SCOREBOARD_UPDATE, entity.getEntityWorld().getRegistryKey(), entity.getType(), entity.getUuid(), "set", objective.getName(), localScores.getOrDefault(objective, 0));
                        RewindEngine.remember(entity.getEntityWorld().getRegistryKey().getValue().toString(), region == null ? entity.getEntityWorld().getTime() : region.time, memory);
                    }

                }
            }


        }


    }

    @Inject(at = @At(value = "HEAD"), method = "removeScore")
    private void onResetScore(ScoreHolder scoreHolder, ScoreboardObjective objective, CallbackInfo info) {
        if ((Object) this instanceof ServerScoreboard && TemporalDisjunctionMod.instance.serverInstance != null) {
            Scores scores = this.scores.get(scoreHolder.getNameForScoreboard());

            if (scores != null && scores.get(objective) != null) {
                Entity entity = scoreHolder.getNameForScoreboard().length() == UUID.randomUUID().toString().length() ?
                        TemporalDisjunctionMod.getEntity(UUID.fromString(scoreHolder.getNameForScoreboard())) : TemporalDisjunctionMod.instance.serverInstance.getPlayerManager().getPlayer(
                        scoreHolder.getNameForScoreboard()
                );
                if (entity != null && !entity.getEntityWorld().isClient()) {
                    DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(entity.getEntityPos(), entity.getEntityWorld().getRegistryKey().getValue().toString());

                    if (region == null || !region.isRewind) {
                        MemoryBundle memory = new MemoryBundle(MemoryBundle.MemoryType.SCOREBOARD_UPDATE, entity.getEntityWorld().getRegistryKey(), entity.getType(), entity.getUuid(), "set", objective.getName(), scores.get(objective).getScore());
                        RewindEngine.remember(entity.getEntityWorld().getRegistryKey().getValue().toString(), region == null ? entity.getEntityWorld().getTime() : region.time, memory);
                    }
                }
            }

        }
    }
}

