package com.infiniteplay.temporaldisjunction.mixin;

import com.infiniteplay.temporaldisjunction.DisjunctionField;
import com.infiniteplay.temporaldisjunction.MemoryBundle;
import com.infiniteplay.temporaldisjunction.RewindEngine;
import com.infiniteplay.temporaldisjunction.ScoreboardInfoAccessor;
import com.infiniteplay.temporaldisjunction.TemporalDisjunctionMod;
import com.infiniteplay.temporaldisjunction.TemporalDisjunctionUnit;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.ServerScoreboard;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.ScoreHolder;
import net.minecraft.world.scores.Scoreboard;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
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
    private Map<String, Object> playerScores;

    @Inject(at = @At("HEAD"), method = "addPlayerToTeam")
    private void onAddPlayerToTeam(String playerName, PlayerTeam team, CallbackInfoReturnable<Boolean> info) {
        Entity entity = temporaldisjunction$resolveEntity(playerName);
        if (entity == null || entity.level().isClientSide()) {
            return;
        }

        DisjunctionField region = temporaldisjunction$getRegion(entity);
        if (temporaldisjunction$shouldRememberTeamChange(playerName, region)) {
            temporaldisjunction$rememberTeam(entity, region, playerName, "join", team);
        }
    }

    @Inject(at = @At("HEAD"), method = "removePlayerFromTeam(Ljava/lang/String;Lnet/minecraft/world/scores/PlayerTeam;)V")
    private void onLeaveTeam(String playerName, PlayerTeam team, CallbackInfo info) {
        Entity entity = temporaldisjunction$resolveEntity(playerName);
        if (entity == null || entity.level().isClientSide()) {
            return;
        }

        DisjunctionField region = temporaldisjunction$getRegion(entity);
        if (temporaldisjunction$shouldRememberTeamChange(playerName, region)) {
            temporaldisjunction$rememberTeam(entity, region, playerName, "leave", team);
        }
    }

    @Inject(at = @At("RETURN"), method = "getOrCreatePlayerInfo")
    private void onGetOrCreatePlayerInfo(String scoreHolderName, CallbackInfoReturnable<Object> info) {
        Object scores = info.getReturnValue();
        if (scores instanceof ScoreboardInfoAccessor accessor) {
            accessor.setScoreHolderName(scoreHolderName);
        }
    }

    @Inject(at = @At("HEAD"), method = "resetAllPlayerScores")
    private void onResetScores(ScoreHolder scoreHolder, CallbackInfo ci) {
        if (!((Object) this instanceof ServerScoreboard) || TemporalDisjunctionMod.instance.serverInstance == null) {
            return;
        }

        String scoreHolderName = scoreHolder.getScoreboardName();
        if (!playerScores.containsKey(scoreHolderName)) {
            return;
        }

        Entity entity = temporaldisjunction$resolveEntity(scoreHolderName);
        if (entity == null || entity.level().isClientSide()) {
            return;
        }

        DisjunctionField region = temporaldisjunction$getRegion(entity);
        if (region == null || !region.isRewind) {
            Object2IntMap<Objective> localScores = ((Scoreboard) (Object) this).listPlayerScores(scoreHolder);
            for (Objective objective : localScores.keySet()) {
                MemoryBundle memory = new MemoryBundle(
                        MemoryBundle.MemoryType.SCOREBOARD_UPDATE,
                        entity.level().dimension(),
                        entity.getType(),
                        entity.getUUID(),
                        "set",
                        objective.getName(),
                        localScores.getOrDefault(objective, 0)
                );
                RewindEngine.remember(temporaldisjunction$dimension(entity), temporaldisjunction$time(entity, region), memory);
            }
        }
    }

    @Inject(at = @At("HEAD"), method = "resetSinglePlayerScore")
    private void onResetScore(ScoreHolder scoreHolder, Objective objective, CallbackInfo info) {
        if (!((Object) this instanceof ServerScoreboard) || TemporalDisjunctionMod.instance.serverInstance == null) {
            return;
        }

        String scoreHolderName = scoreHolder.getScoreboardName();
        Object2IntMap<Objective> scores = ((Scoreboard) (Object) this).listPlayerScores(scoreHolder);
        if (!scores.containsKey(objective)) {
            return;
        }

        Entity entity = temporaldisjunction$resolveEntity(scoreHolderName);
        if (entity == null || entity.level().isClientSide()) {
            return;
        }

        DisjunctionField region = temporaldisjunction$getRegion(entity);
        if (region == null || !region.isRewind) {
            MemoryBundle memory = new MemoryBundle(
                    MemoryBundle.MemoryType.SCOREBOARD_UPDATE,
                    entity.level().dimension(),
                    entity.getType(),
                    entity.getUUID(),
                    "set",
                    objective.getName(),
                    scores.getInt(objective)
            );
            RewindEngine.remember(temporaldisjunction$dimension(entity), temporaldisjunction$time(entity, region), memory);
        }
    }

    @Unique
    private void temporaldisjunction$rememberTeam(
            Entity entity,
            DisjunctionField region,
            String scoreHolderName,
            String action,
            PlayerTeam team
    ) {
        MemoryBundle memory = new MemoryBundle(
                MemoryBundle.MemoryType.TEAM_UPDATE,
                entity.level().dimension(),
                entity.getUUID(),
                entity.position(),
                scoreHolderName,
                action,
                team.getName()
        );
        RewindEngine.remember(temporaldisjunction$dimension(entity), temporaldisjunction$time(entity, region), memory);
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

    @Unique
    private boolean temporaldisjunction$shouldRememberTeamChange(String scoreHolderName, DisjunctionField region) {
        return region == null || !region.isRewind;
    }

    @Unique
    private DisjunctionField temporaldisjunction$getRegion(Entity entity) {
        return TemporalDisjunctionUnit.getDisjunctionFieldOf(entity.position(), temporaldisjunction$dimension(entity));
    }

    @Unique
    private String temporaldisjunction$dimension(Entity entity) {
        return entity.level().dimension().identifier().toString();
    }

    @Unique
    private long temporaldisjunction$time(Entity entity, DisjunctionField region) {
        return region == null ? entity.level().getGameTime() : region.time;
    }
}
