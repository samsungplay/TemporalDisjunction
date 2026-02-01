package com.infiniteplay.temporaldisjunction.mixin;


import com.infiniteplay.temporaldisjunction.*;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.mojang.authlib.GameProfile;
import com.mojang.datafixers.util.Either;
import net.minecraft.block.HorizontalFacingBlock;
import net.minecraft.entity.Entity;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.network.packet.s2c.play.GameStateChangeS2CPacket;
import net.minecraft.network.packet.s2c.play.PositionFlag;
import net.minecraft.server.network.ServerPlayNetworkHandler;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.stat.Stats;
import net.minecraft.text.Text;
import net.minecraft.util.Unit;
import net.minecraft.util.math.*;
import net.minecraft.world.ServerWorldAccess;
import net.minecraft.world.World;
import net.minecraft.world.attribute.WorldEnvironmentAttributeAccess;
import net.minecraft.world.attribute.BedRule;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.*;

@Mixin(ServerPlayerEntity.class)
public abstract class ServerPlayerEntityMixin extends PlayerEntity implements ServerPlayerEntityAccessor {


    public ServerPlayerEntityMixin(World world, GameProfile profile) {
        super(world, profile);
    }

    @Shadow
    protected abstract boolean isBedObstructed(BlockPos pos, Direction direction);


    @Shadow
    public ServerPlayNetworkHandler networkHandler;

    @Shadow
    public abstract void sendMessage(Text message, boolean actionBar);

    @Shadow
    public abstract void tick();


    @Shadow
    public abstract Entity getCameraEntity();


    @Shadow
    public abstract void setSpawnPoint(@Nullable ServerPlayerEntity.Respawn respawn, boolean sendMessage);

    @Shadow
    public abstract boolean teleport(ServerWorld world, double destX, double destY, double destZ, Set<PositionFlag> flags, float yaw, float pitch, boolean resetCamera);


    @Shadow
    @Nullable
    public abstract ServerPlayerEntity.Respawn getRespawn();

    @Shadow
    protected abstract boolean isBedWithinRange(BlockPos pos, Direction direction);

    DisjunctionField lastEnteredRegion;


    @Inject(at = @At(value = "HEAD"), method = "addExperience")
    private void onAddExperience(int exp, CallbackInfo info) {

        DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(this.getEntityPos(), this.getEntityWorld().getRegistryKey().getValue().toString());

        if (region == null || !region.isRewind) {
            long time = region == null ? this.getEntityWorld().getTime() : region.time;

            MemoryBundle memory = new MemoryBundle(MemoryBundle.MemoryType.EXP_UPDATE, this.getEntityWorld().getRegistryKey(), this.getEntityPos(), this.getUuid(), totalExperience, experienceLevel);

            RewindEngine.remember(this.getEntityWorld().getRegistryKey().getValue().toString(), time, memory);


        }


    }

    @Inject(at = @At(value = "HEAD"), method = "setExperienceLevel")
    private void onSetExperienceLevel(int level, CallbackInfo info) {

        DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(this.getEntityPos(), getEntityWorld().getRegistryKey().getValue().toString());

        if (region == null || !region.isRewind) {
            long time = region == null ? this.getEntityWorld().getTime() : region.time;

            MemoryBundle memory = new MemoryBundle(MemoryBundle.MemoryType.EXP_UPDATE, this.getEntityWorld().getRegistryKey(), this.getEntityPos(), this.getUuid(), totalExperience, experienceLevel);

            RewindEngine.remember(this.getEntityWorld().getRegistryKey().getValue().toString(), time, memory);

        }


    }

    @Inject(at = @At(value = "HEAD"), method = "addExperienceLevels")
    private void onAddExperienceLevels(int levels, CallbackInfo info) {

        DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(this.getEntityPos(), getEntityWorld().getRegistryKey().getValue().toString());

        if (region == null || !region.isRewind) {
            long time = region == null ? this.getEntityWorld().getTime() : region.time;

            MemoryBundle memory = new MemoryBundle(MemoryBundle.MemoryType.EXP_UPDATE, this.getEntityWorld().getRegistryKey(), this.getEntityPos(), this.getUuid(), totalExperience, experienceLevel);

            RewindEngine.remember(this.getEntityWorld().getRegistryKey().getValue().toString(), time, memory);

        }


    }


    @Inject(at = @At(value = "HEAD"), method = "setExperiencePoints")
    private void onSetExperiencePoints(int exp, CallbackInfo info) {

        DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(this.getEntityPos(), getEntityWorld().getRegistryKey().getValue().toString());

        if (region == null || !region.isRewind) {
            long time = region == null ? this.getEntityWorld().getTime() : region.time;

            MemoryBundle memory = new MemoryBundle(MemoryBundle.MemoryType.EXP_UPDATE, this.getEntityWorld().getRegistryKey(), this.getEntityPos(), this.getUuid(), totalExperience, experienceLevel);

            RewindEngine.remember(this.getEntityWorld().getRegistryKey().getValue().toString(), time, memory);

        }


    }


    @Inject(at = @At(value = "HEAD"), method = "teleport")
    private void onMoveToWorld(ServerWorld world, double destX, double destY, double destZ, Set<PositionFlag> flags, float yaw, float pitch, boolean resetCamera, CallbackInfoReturnable<Boolean> info) {
        DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(this.getEntityPos(), world.getRegistryKey().getValue().toString());

        if ((region == null || !region.isRewind) &&
                world.getRegistryKey() != getEntityWorld().getRegistryKey()) {
            long time = region == null ? this.getEntityWorld().getTime() : region.time;

            MemoryBundle memory = new MemoryBundle(MemoryBundle.MemoryType.PLAYER_DIMENSION_UPDATE, this.getEntityWorld().getRegistryKey(), this.getEntityPos(), this.getUuid());

            RewindEngine.remember(this.getEntityWorld().getRegistryKey().getValue().toString(), time, memory);

        }

    }


    @Inject(at = @At(value = "HEAD"), method = "setCameraEntity")
    private void onSetCameraEntity(Entity entity, CallbackInfo info) {

        DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(this.getEntityPos(), getEntityWorld().getRegistryKey().getValue().toString());


        if (region == null || !region.isRewind) {

            UUID cameraEntityUUID = this.getCameraEntity().getUuid();
            UUID playerEntityUUID = this.getUuid();

            if (!cameraEntityUUID.equals(playerEntityUUID)) {
                long time = region == null ? getEntityWorld().getTime() : region.time;

                MemoryBundle memory = new MemoryBundle(MemoryBundle.MemoryType.SET_CAMERA_ENTITY, getEntityWorld().getRegistryKey(), this.getEntityPos(), cameraEntityUUID, playerEntityUUID);

                //TemporalDisjunctionMod.LOGGER.info("set camera entity memory saved");
                RewindEngine.remember(getEntityWorld().getRegistryKey().getValue().toString(), time, memory);
            }
        }
    }

    @Redirect(
            method = "trySleep",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/server/world/ServerWorld;getEnvironmentAttributes()Lnet/minecraft/world/attribute/WorldEnvironmentAttributeAccess;"
            )
    )
    private WorldEnvironmentAttributeAccess modifySleepEnvironmentAttributes(ServerWorld world, BlockPos pos) {
        DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(
                new Vec3d(pos.getX(), pos.getY(), pos.getZ()),
                world.getRegistryKey().getValue().toString()
        );
        if (region == null) {
            return world.getEnvironmentAttributes();
        }

        long regionTime = world.getDimension().hasFixedTime()
                ? world.getTimeOfDay()
                : region.timeOfDay % 24000L;
        return FieldLightingProvider.buildEnvironmentAccess(world, regionTime, region);
    }

    @Redirect(
            method = "trySleep",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/attribute/BedRule;canSleep(Lnet/minecraft/world/World;)Z"
            )
    )
    private boolean modifyCanSleep(BedRule bedRule, World world, BlockPos pos) {
        BedRule.Condition condition = bedRule.canSleep();
        if (condition == BedRule.Condition.ALWAYS) {
            return true;
        }
        if (condition == BedRule.Condition.NEVER) {
            return false;
        }
        return isRegionNightForSleep(world, pos);
    }

    @Redirect(
            method = "trySleep",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/attribute/BedRule;canSetSpawn(Lnet/minecraft/world/World;)Z"
            )
    )
    private boolean modifyCanSetSpawn(BedRule bedRule, World world, BlockPos pos) {
        BedRule.Condition condition = bedRule.canSetSpawn();
        if (condition == BedRule.Condition.ALWAYS) {
            return true;
        }
        if (condition == BedRule.Condition.NEVER) {
            return false;
        }
        return isRegionNightForSleep(world, pos);
    }

    @Unique
    private boolean isRegionNightForSleep(World world, BlockPos pos) {
        if (!(world instanceof ServerWorld serverWorld)) {
            return world.isNight();
        }
        DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(
                new Vec3d(pos.getX(), pos.getY(), pos.getZ()),
                world.getRegistryKey().getValue().toString()
        );
        if (region == null) {
            return world.isNight();
        }
        if (serverWorld.getDimension().hasFixedTime()) {
            return false;
        }
        if (region.isThundering(serverWorld.getDimension())) {
            return true;
        }
        return !region.isDay(serverWorld.getDimension());
    }

    @Unique
    private boolean isInsideSomeField = false;

    @Override
    public boolean isInsideSomeField() {
        return isInsideSomeField;
    }

    @Inject(at = @At(value = "HEAD"), method = "tick")
    private void onTick(CallbackInfo info) {


        DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(this.getEntityPos(), getEntityWorld().getRegistryKey().getValue().toString());


        if (region != null && (lastEnteredRegion == null || !lastEnteredRegion.equals(region)) && !this.getEntityWorld().isClient()) {

            Entity thisEntity = this;
            if (lastEnteredRegion != null)
                lastEnteredRegion.onLeaveRegion(thisEntity);
            lastEnteredRegion = region;

//            if (!this.hasStatusEffect(ModStatusEffects.TEMPORAL_INSULATION))
                region.onEnterRegion(thisEntity);

//            this.sendMessage(new LiteralText("Entered a quantum region"),false);
            isInsideSomeField = true;

        } else if (region == null && lastEnteredRegion != null && !this.getEntityWorld().isClient()) {
            Entity thisEntity = this;
//            if (!this.hasStatusEffect(ModStatusEffects.TEMPORAL_INSULATION))
                lastEnteredRegion.onLeaveRegion(thisEntity);
            lastEnteredRegion = null;
            isInsideSomeField = false;
//            this.sendMessage(new LiteralText("Left a quantum region"),false);



        }


    }

    @Inject(at = @At(value = "HEAD"), method = "setSpawnPoint")
    private void onSetSpawnPoint(ServerPlayerEntity.Respawn respawn, boolean sendMessage, CallbackInfo info) {
        //TemporalDisjunctionMod.LOGGER.info("set player spawn point event fired!");

        DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(getEntityPos(), getEntityWorld().getRegistryKey().getValue().toString());

        if (region == null || !region.isRewind) {
            long time = region == null ? this.getEntityWorld().getTime() : region.time;

            ServerPlayerEntity.Respawn oldRespawn = getRespawn();

            MemoryBundle memory = new MemoryBundle(MemoryBundle.MemoryType.SET_PLAYER_SPAWN, getEntityWorld().getRegistryKey(), this.getUuid(), oldRespawn, sendMessage);

            RewindEngine.remember(getEntityWorld().getRegistryKey().getValue().toString(), time, memory);
        }

    }


}
