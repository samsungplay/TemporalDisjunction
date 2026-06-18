package com.infiniteplay.temporaldisjunction.mixin;

import com.infiniteplay.temporaldisjunction.DisjunctionField;
import com.infiniteplay.temporaldisjunction.MemoryBundle;
import com.infiniteplay.temporaldisjunction.RewindEngine;
import com.infiniteplay.temporaldisjunction.ServerPlayerEntityAccessor;
import com.infiniteplay.temporaldisjunction.TemporalDisjunctionUnit;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.attribute.BedRule;
import net.minecraft.world.attribute.EnvironmentAttributeSystem;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Relative;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Set;
import java.util.UUID;

@Mixin(ServerPlayer.class)
public abstract class ServerPlayerEntityMixin extends Player implements ServerPlayerEntityAccessor {

    @Unique private DisjunctionField lastEnteredRegion;
    @Unique private boolean isInsideSomeField = false;

    public ServerPlayerEntityMixin(Level level, GameProfile profile) {
        super(level, profile);
    }

    @Shadow
    public abstract ServerLevel level();

    @Shadow
    public abstract Entity getCamera();

    @Shadow
    public abstract ServerPlayer.RespawnConfig getRespawnConfig();

    @Inject(
            method = "drop(Lnet/minecraft/world/item/ItemStack;ZZ)Lnet/minecraft/world/entity/item/ItemEntity;",
            at = @At("HEAD")
    )
    private void clearMTDURegionOnDrop(
            ItemStack stack,
            boolean randomDirection,
            boolean retainOwnership,
            CallbackInfoReturnable<ItemEntity> info
    ) {
        TemporalDisjunctionUnit.clearMTDURegion(stack);
    }

    @Inject(at = @At("HEAD"), method = "giveExperiencePoints")
    private void onAddExperience(int exp, CallbackInfo info) {
        snapshotExperience();
    }

    @Inject(at = @At("HEAD"), method = "setExperienceLevels")
    private void onSetExperienceLevel(int level, CallbackInfo info) {
        snapshotExperience();
    }

    @Inject(at = @At("HEAD"), method = "giveExperienceLevels")
    private void onAddExperienceLevels(int levels, CallbackInfo info) {
        snapshotExperience();
    }

    @Inject(at = @At("HEAD"), method = "setExperiencePoints")
    private void onSetExperiencePoints(int exp, CallbackInfo info) {
        snapshotExperience();
    }

    @Inject(at = @At("HEAD"), method = "teleportTo(Lnet/minecraft/server/level/ServerLevel;DDDLjava/util/Set;FFZ)Z")
    private void onMoveToWorld(
            ServerLevel level,
            double destX,
            double destY,
            double destZ,
            Set<Relative> relatives,
            float yaw,
            float pitch,
            boolean resetCamera,
            CallbackInfoReturnable<Boolean> info
    ) {
        if (level.dimension().equals(this.level().dimension())) {
            return;
        }

        String dimension = this.level().dimension().identifier().toString();
        DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(this.position(), dimension);

        if (region == null || !region.isRewind) {
            long time = region == null ? this.level().getGameTime() : region.time;
            MemoryBundle memory = new MemoryBundle(
                    MemoryBundle.MemoryType.PLAYER_DIMENSION_UPDATE,
                    this.level().dimension(),
                    this.position(),
                    this.getUUID()
            );

            RewindEngine.remember(dimension, time, memory);
        }
    }

    @Inject(at = @At("HEAD"), method = "setCamera")
    private void onSetCameraEntity(Entity entity, CallbackInfo info) {
        String dimension = this.level().dimension().identifier().toString();
        DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(this.position(), dimension);

        if (region == null || !region.isRewind) {
            Entity camera = this.getCamera();
            UUID cameraEntityUUID = camera.getUUID();
            UUID playerEntityUUID = this.getUUID();

            if (!cameraEntityUUID.equals(playerEntityUUID)) {
                long time = region == null ? this.level().getGameTime() : region.time;
                MemoryBundle memory = new MemoryBundle(
                        MemoryBundle.MemoryType.SET_CAMERA_ENTITY,
                        this.level().dimension(),
                        this.position(),
                        cameraEntityUUID,
                        playerEntityUUID
                );

                RewindEngine.remember(dimension, time, memory);
            }
        }
    }

    @Redirect(
            method = "startSleepInBed",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/server/level/ServerLevel;environmentAttributes()Lnet/minecraft/world/attribute/EnvironmentAttributeSystem;"
            )
    )
    private EnvironmentAttributeSystem modifySleepEnvironmentAttributes(ServerLevel level, BlockPos pos) {
        DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(
                Vec3.atLowerCornerOf(pos),
                level.dimension().identifier().toString()
        );
        if (region == null) {
            return level.environmentAttributes();
        }

        long regionTime = level.dimensionType().hasFixedTime()
                ? level.getOverworldClockTime()
                : region.timeOfDay % 24000L;
        EnvironmentAttributeSystem.Builder builder = EnvironmentAttributeSystem.builder().addDefaultLayers(level);
        level.dimensionType().timelines().forEach(timeline -> builder.addTimelineLayer(timeline, clock -> regionTime));
        return builder.build();
    }

    @Redirect(
            method = "startSleepInBed",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/attribute/BedRule;canSleep(Lnet/minecraft/world/level/Level;)Z"
            )
    )
    private boolean modifyCanSleep(BedRule bedRule, Level level, BlockPos pos) {
        return testBedRule(bedRule.canSleep(), level, pos);
    }

    @Redirect(
            method = "startSleepInBed",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/attribute/BedRule;canSetSpawn(Lnet/minecraft/world/level/Level;)Z"
            )
    )
    private boolean modifyCanSetSpawn(BedRule bedRule, Level level, BlockPos pos) {
        return testBedRule(bedRule.canSetSpawn(), level, pos);
    }

    @Override
    public boolean isInsideSomeField() {
        return isInsideSomeField;
    }

    @Inject(at = @At("HEAD"), method = "tick")
    private void onTick(CallbackInfo info) {
        ServerLevel level = this.level();
        DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(
                this.position(),
                level.dimension().identifier().toString()
        );

        if (region != null && (lastEnteredRegion == null || !lastEnteredRegion.equals(region))) {
            Entity thisEntity = this;
            if (lastEnteredRegion != null) {
                lastEnteredRegion.onLeaveRegion(thisEntity);
            }
            lastEnteredRegion = region;
            region.onEnterRegion(thisEntity);
            isInsideSomeField = true;
            TemporalDisjunctionUnit.sendTimeSync((ServerPlayer) (Object) this);
        } else if (region == null && lastEnteredRegion != null) {
            Entity thisEntity = this;
            lastEnteredRegion.onLeaveRegion(thisEntity);
            lastEnteredRegion = null;
            isInsideSomeField = false;
            TemporalDisjunctionUnit.sendTimeSync((ServerPlayer) (Object) this);
        }
    }

    @Inject(at = @At("HEAD"), method = "setRespawnPosition")
    private void onSetSpawnPoint(ServerPlayer.RespawnConfig respawnConfig, boolean sendMessage, CallbackInfo info) {
        if (RewindEngine.isReplaying()) {
            return;
        }

        String dimension = this.level().dimension().identifier().toString();
        DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(this.position(), dimension);

        if (region == null || !region.isRewind) {
            long time = region == null ? this.level().getGameTime() : region.time;
            ServerPlayer.RespawnConfig oldRespawn = getRespawnConfig();

            MemoryBundle memory = new MemoryBundle(
                    MemoryBundle.MemoryType.SET_PLAYER_SPAWN,
                    this.level().dimension(),
                    this.getUUID(),
                    respawnConfig,
                    oldRespawn,
                    sendMessage
            );

            RewindEngine.remember(dimension, time, memory);
        }
    }

    @Unique
    private void snapshotExperience() {
        String dimension = this.level().dimension().identifier().toString();
        DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(this.position(), dimension);

        if (region == null || !region.isRewind) {
            long time = region == null ? this.level().getGameTime() : region.time;
            MemoryBundle memory = new MemoryBundle(
                    MemoryBundle.MemoryType.EXP_UPDATE,
                    this.level().dimension(),
                    this.position(),
                    this.getUUID(),
                    totalExperience,
                    experienceLevel
            );

            RewindEngine.remember(dimension, time, memory);
        }
    }

    @Unique
    private boolean testBedRule(BedRule.Rule rule, Level level, BlockPos pos) {
        if (rule == BedRule.Rule.ALWAYS) {
            return true;
        }
        if (rule == BedRule.Rule.NEVER) {
            return false;
        }

        return isRegionNightForSleep(level, pos);
    }

    @Unique
    private boolean isRegionNightForSleep(Level level, BlockPos pos) {
        DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(
                Vec3.atLowerCornerOf(pos),
                level.dimension().identifier().toString()
        );
        if (region == null || !(level instanceof ServerLevel serverLevel)) {
            return BedRule.Rule.WHEN_DARK.test(level);
        }
        if (serverLevel.dimensionType().hasFixedTime()) {
            return false;
        }
        if (region.isThundering(serverLevel.dimensionType())) {
            return true;
        }
        return !region.isDay(serverLevel.dimensionType());
    }
}
