package com.infiniteplay.temporaldisjunction.mixin;

import com.infiniteplay.temporaldisjunction.DisjunctionField;
import com.infiniteplay.temporaldisjunction.MemoryBundle;
import com.infiniteplay.temporaldisjunction.RewindEngine;
import com.infiniteplay.temporaldisjunction.TemporalDisjunctionUnit;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.attribute.EnvironmentAttribute;
import net.minecraft.world.attribute.EnvironmentAttributeSystem;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.entity.ConversionParams;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityReference;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Leashable;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.NeutralMob;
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

import java.util.UUID;

@Mixin(Mob.class)
public abstract class MobEntityMixin extends LivingEntity implements Leashable {
    protected MobEntityMixin(EntityType<? extends LivingEntity> entityType, Level level) {
        super(entityType, level);
    }

    @Shadow
    public abstract LivingEntity getTarget();

    @Shadow
    protected GoalSelector targetSelector;

    @Inject(at = @At("HEAD"), method = "setTarget")
    private void temporaldisjunction$rememberTargetChange(LivingEntity target, CallbackInfo info) {
        if (this.level().isClientSide() || RewindEngine.isReplaying()) {
            if (RewindEngine.isReplaying()) {
                temporaldisjunction$stopRunningTargetGoals();
            }
            return;
        }

        LivingEntity oldTarget = this.getTarget();
        if (temporaldisjunction$sameEntity(oldTarget, target)) {
            return;
        }

        DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(
                this.position(),
                this.level().dimension().identifier().toString()
        );
        if (region != null && region.isRewind) {
            return;
        }

        NeutralMob neutralMob = this instanceof NeutralMob neutral ? neutral : null;
        LivingEntity oldLastHurtByMob = neutralMob == null ? null : neutralMob.getLastHurtByMob();
        EntityReference<LivingEntity> oldPersistentAngerTarget = neutralMob == null ? null : neutralMob.getPersistentAngerTarget();
        long oldPersistentAngerEndTime = neutralMob == null ? 0L : neutralMob.getPersistentAngerEndTime();
        long time = region == null ? this.level().getGameTime() : region.time;

        MemoryBundle memory = new MemoryBundle(
                MemoryBundle.MemoryType.ENTITY_TARGET_UPDATE,
                this.level().dimension(),
                this.getUUID(),
                this.position(),
                oldTarget == null ? null : oldTarget.getUUID(),
                oldLastHurtByMob == null ? null : oldLastHurtByMob.getUUID(),
                oldPersistentAngerTarget,
                oldPersistentAngerEndTime
        );
        RewindEngine.remember(this.level().dimension().identifier().toString(), time, memory);
    }

    @Unique
    private boolean temporaldisjunction$sameEntity(Entity first, Entity second) {
        if (first == null || second == null) {
            return first == second;
        }
        return first.getUUID().equals(second.getUUID());
    }

    @Unique
    private void temporaldisjunction$stopRunningTargetGoals() {
        for (WrappedGoal goal : this.targetSelector.getAvailableGoals()) {
            if (goal.isRunning()) {
                goal.stop();
            }
        }
    }

    @Inject(
            at = @At("HEAD"),
            method = "convertTo(Lnet/minecraft/world/entity/EntityType;Lnet/minecraft/world/entity/ConversionParams;Lnet/minecraft/world/entity/ConversionParams$AfterConversion;)Lnet/minecraft/world/entity/Mob;",
            cancellable = true
    )
    private <T extends Mob> void temporaldisjunction$suppressConversionDuringRewind(
            EntityType<T> entityType,
            ConversionParams conversionParams,
            ConversionParams.AfterConversion<T> afterConversion,
            CallbackInfoReturnable<T> info
    ) {
        if (temporaldisjunction$isNonImmuneInRewindRegion()) {
            info.setReturnValue(null);
        }
    }

    @Inject(
            at = @At("HEAD"),
            method = "convertTo(Lnet/minecraft/world/entity/EntityType;Lnet/minecraft/world/entity/ConversionParams;Lnet/minecraft/world/entity/EntitySpawnReason;Lnet/minecraft/world/entity/ConversionParams$AfterConversion;)Lnet/minecraft/world/entity/Mob;",
            cancellable = true
    )
    private <T extends Mob> void temporaldisjunction$suppressConversionDuringRewind(
            EntityType<T> entityType,
            ConversionParams conversionParams,
            EntitySpawnReason spawnReason,
            ConversionParams.AfterConversion<T> afterConversion,
            CallbackInfoReturnable<T> info
    ) {
        if (temporaldisjunction$isNonImmuneInRewindRegion()) {
            info.setReturnValue(null);
        }
    }

    @Unique
    private boolean temporaldisjunction$isNonImmuneInRewindRegion() {
        if (this.level().isClientSide()) {
            return false;
        }

        DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(
                this.position(),
                this.level().dimension().identifier().toString()
        );
        return region != null && region.isRewind && !TemporalDisjunctionUnit.isEntityImmune(this);
    }

    @Inject(at = @At("HEAD"), method = "serverAiStep", cancellable = true)
    private void temporaldisjunction$suppressServerAiDuringRewind(CallbackInfo info) {
        if (temporaldisjunction$isNonImmuneInRewindRegion()) {
            info.cancel();
        }
    }

    private void snapshotLeashData(Entity previousLeashHolder) {
        String dimension = this.level().dimension().identifier().toString();
        DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(this.position(), dimension);
        if (region == null || !region.isRewind) {
            long time = region == null ? this.level().getGameTime() : region.time;
            UUID previousLeashHolderUUID = previousLeashHolder != null ? previousLeashHolder.getUUID() : null;
            MemoryBundle memory = new MemoryBundle(
                    MemoryBundle.MemoryType.LEASH_UPDATE,
                    this.level().dimension(),
                    this.getUUID(),
                    previousLeashHolderUUID
            );
            RewindEngine.remember(dimension, time, memory);
        }
    }

    @Override
    public void setLeashedTo(Entity leashHolder, boolean broadcastPacket) {
        if (!this.level().isClientSide()) {
            snapshotLeashData(this.getLeashHolder());
        }

        Leashable.super.setLeashedTo(leashHolder, broadcastPacket);
    }

    @Override
    public void removeLeash() {
        Entity previousLeashHolder = this.getLeashHolder();

        if (!this.level().isClientSide() && previousLeashHolder != null) {
            snapshotLeashData(previousLeashHolder);
        }
        Leashable.super.removeLeash();
    }

    @Override
    public void dropLeash() {
        Entity previousLeashHolder = this.getLeashHolder();
        if (!this.level().isClientSide() && previousLeashHolder != null) {
            snapshotLeashData(previousLeashHolder);
        }
        Leashable.super.dropLeash();
    }

    @Redirect(
            method = "isSunBurnTick",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/attribute/EnvironmentAttributeSystem;getValue(Lnet/minecraft/world/attribute/EnvironmentAttribute;Lnet/minecraft/world/phys/Vec3;)Ljava/lang/Object;"
            )
    )
    private Object modifyEnvironmentAttributes(
            EnvironmentAttributeSystem attributes,
            EnvironmentAttribute<?> attribute,
            Vec3 pos
    ) {
        Level level = this.level();
        if (level.isClientSide()) {
            return attributes.getValue(attribute, pos);
        }

        DisjunctionField field = TemporalDisjunctionUnit.getDisjunctionFieldOf(
                this.position(),
                level.dimension().identifier().toString()
        );
        if (field == null) {
            return attributes.getValue(attribute, pos);
        }

        long regionTime = level.dimensionType().hasFixedTime()
                ? level.getOverworldClockTime()
                : field.timeOfDay % 24000L;
        if (level instanceof ServerLevel serverLevel) {
            EnvironmentAttributeSystem.Builder builder = EnvironmentAttributeSystem.builder().addDefaultLayers(serverLevel);
            serverLevel.dimensionType().timelines().forEach(timeline -> builder.addTimelineLayer(timeline, clock -> regionTime));
            return builder.build().getValue(attribute, pos);
        }
        return attributes.getValue(attribute, pos);
    }
}
