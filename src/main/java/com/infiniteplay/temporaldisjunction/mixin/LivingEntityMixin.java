package com.infiniteplay.temporaldisjunction.mixin;

import com.infiniteplay.temporaldisjunction.*;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.ProblemReporter;
import net.minecraft.util.Util;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityEquipment;
import net.minecraft.world.entity.EntityReference;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.ai.attributes.AttributeMap;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.DefaultAttributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.TagValueOutput;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.*;

@Mixin(LivingEntity.class)
public abstract class LivingEntityMixin extends Entity implements LivingEntityAccessor {
    @Mutable
    @Shadow
    @Final
    private AttributeMap attributes;

    @Shadow
    @Final
    protected EntityEquipment equipment;

    @Shadow
    public abstract boolean addEffect(MobEffectInstance effect);

    @Shadow
    public abstract boolean hasEffect(net.minecraft.core.Holder<MobEffect> effect);

    @Shadow
    public abstract Collection<MobEffectInstance> getActiveEffects();

    @Shadow
    public abstract LivingEntity getLastHurtByMob();

    @Shadow
    public abstract int getLastHurtByMobTimestamp();

    @Shadow
    public abstract void makePoofParticles();

    public LivingEntityMixin(EntityType<?> type, Level world) {
        super(type, world);
    }

    @Unique
    private int rewindDeathTime;

    @Unique
    private long rewindDeathClientStartMillis = Long.MIN_VALUE;

    @Unique
    private int rewindReviveTicks;

    @Override
    public int getRewindDeathTime() {
        if (this.level().isClientSide()) {
            if (rewindDeathClientStartMillis == Long.MIN_VALUE) {
                return 0;
            }

            long elapsedMillis = Util.getMillis() - rewindDeathClientStartMillis;
            if (elapsedMillis >= 20L * 50L) {
                rewindDeathClientStartMillis = Long.MIN_VALUE;
                rewindDeathTime = 0;
                return 0;
            }

            int computed = (int) (elapsedMillis / 50L) + 1;
            rewindDeathTime = computed;
            return computed;
        }
        return rewindDeathTime;
    }

    @Override
    public void setRewindDeathTime(int rewindDeathTime) {
        this.rewindDeathTime = rewindDeathTime;
        if (this.level().isClientSide()) {
            rewindDeathClientStartMillis = rewindDeathTime > 0 ? Util.getMillis() : Long.MIN_VALUE;
        }
    }

    @Override
    public void setRewindReviveTicks(int rewindReviveTicks) {
        this.rewindReviveTicks = rewindReviveTicks;
    }

    @Override
    public int getRewindReviveTicks() {
        return rewindReviveTicks;
    }

    @Override
    public void rewindStatusEffectDurations(long rewindStep) {
        for (MobEffectInstance effect : this.getActiveEffects()) {
            ((StatusEffectInstanceAccessor) effect).rewindDuration(rewindStep);
        }
    }


    @ModifyExpressionValue(
            method = "tickEffects",
            at = @At(
                    value = "INVOKE",
                    target = "Ljava/util/Map;get(Ljava/lang/Object;)Ljava/lang/Object;"
            )
    )
    private Object onGetStatusEffect(Object original) {
        ((StatusEffectInstanceAccessor) original).setEntityInstance((LivingEntity) (Object) this);

        return original;
    }

    @ModifyExpressionValue(
            method = "tickEffects",
            at = @At(
                    value = "INVOKE",
                    target = "Ljava/util/Iterator;next()Ljava/lang/Object;", ordinal = 1)
    )
    private Object modifyIteratorNext(Object original) {
        ((StatusEffectInstanceAccessor) original).setEntityInstance((LivingEntity) (Object) this);
        return original;
    }

    @Inject(method = "tickEffects", at = @At("TAIL"))
    private void onTickStatusEffectsEnd(CallbackInfo ci) {
        if (entityData.get(TEMPORAL_INSULATED) && !this.hasEffect(ModStatusEffects.TEMPORAL_INSULATION)) {
            entityData.set(TEMPORAL_INSULATED, false);
        }
    }

    @Inject(method = "tickEffects", at = @At("HEAD"), cancellable = true)
    private void temporaldisjunction$gateTickEffects(CallbackInfo ci) {
        if (this.level().isClientSide()) {
            return;
        }

        DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(
                this.position(),
                this.level().dimension().identifier().toString()
        );


        if ( TemporalDisjunctionUnit.isEntityImmune(this)) {
            if (!SharedRegionClockManager.getClock(1.0f).shouldRun()) {
                ci.cancel();
            }
            return;
        }

        float timeMultiplier = region == null ? 1.0f : region.getTimeMultiplier();
        if (!SharedRegionClockManager.getClock(timeMultiplier).shouldRun()) {
            ci.cancel();
            return;
        }

        if (region != null && region.isRewind) {
            this.rewindStatusEffectDurations(region.time);
            ci.cancel();
        }
    }

    @Inject(at = @At(value = "HEAD"), method = "handleEntityEvent", cancellable = true)
    private void onHandleStatus(byte status, CallbackInfo ci) {
        if (this.level().isClientSide() && rewindReviveTicks > 0 && (status == (byte) 3 || status == (byte) 60)) {
            ci.cancel();
            return;
        }

        if (status == (byte) 127) {
            ((ILivingEntity) (Object) this).setDeathTime(0);
            ((ILivingEntity) (Object) this).temporaldisjunction$setHurtTime(0);
            ((ILivingEntity) (Object) this).setDead(false);
            if (this.level().isClientSide() && ((LivingEntity) (Object) this).getHealth() <= 0.0F) {
                ((LivingEntity) (Object) this).setHealth(1.0F);
            }
            this.setPose(net.minecraft.world.entity.Pose.STANDING);
            this.refreshDimensions();
            if (this.level().isClientSide() && !((Object) this instanceof Player)) {
                this.makePoofParticles();
            }
            this.setRewindDeathTime(1);
            this.setRewindReviveTicks(60);
        }
    }

    @Unique
    private boolean isTemporalInsulatorSuitEquipped() {
        ItemStack helmet = this.equipment.get(EquipmentSlot.HEAD);
        ItemStack chestplate = this.equipment.get(EquipmentSlot.CHEST);
        ItemStack leggings = this.equipment.get(EquipmentSlot.LEGS);
        ItemStack boots = this.equipment.get(EquipmentSlot.FEET);

        return TemporalDisjunctionUnit.isItemImmuneToRewindEffects(helmet) &&
                TemporalDisjunctionUnit.isItemImmuneToRewindEffects(chestplate) &&
                TemporalDisjunctionUnit.isItemImmuneToRewindEffects(leggings) &&
                TemporalDisjunctionUnit.isItemImmuneToRewindEffects(boots);
    }


    @Override
    public EntityDataAccessor<Boolean> getTemporalInsulationTrackedDataKey() {
        return TEMPORAL_INSULATED;
    }

    @Unique


    @Override
    public boolean hasTemporalInsulation() {
        return entityData.get(TEMPORAL_INSULATED);
    }

    @Unique
    private static final EntityDataAccessor<Boolean> TEMPORAL_INSULATED =
            SynchedEntityData.defineId(LivingEntity.class, EntityDataSerializers.BOOLEAN);

    @Inject(method = "defineSynchedData", at = @At("HEAD"))
    private void onInit(SynchedEntityData.Builder builder, CallbackInfo ci) {
        builder.define(TEMPORAL_INSULATED, false);
    }


    @Inject(at = @At(value = "HEAD"), method = "tick")
    private void onTick(CallbackInfo ci) {


        if (!this.level().isClientSide()) {
            if (isTemporalInsulatorSuitEquipped()) {
                this.addEffect(new MobEffectInstance(ModStatusEffects.TEMPORAL_INSULATION, 20 * 3, 0, true, false));
            }
        }

        if (rewindReviveTicks > 0) {
            rewindReviveTicks--;
            ((ILivingEntity) (Object) this).setDeathTime(0);
            ((ILivingEntity) (Object) this).temporaldisjunction$setHurtTime(0);
            ((ILivingEntity) (Object) this).setDead(false);
            if (((LivingEntity) (Object) this).getHealth() <= 0.0F) {
                ((LivingEntity) (Object) this).setHealth(1.0F);
            }
        }

        if (rewindDeathTime > 0) {
            rewindDeathTime++;
            if (rewindDeathTime == 20) {
                rewindDeathTime = 0;
            }
        }
    }

    @Inject(method = "isDeadOrDying", at = @At("HEAD"), cancellable = true)
    private void temporaldisjunction$keepRevivingEntityAlive(CallbackInfoReturnable<Boolean> cir) {
        if (rewindReviveTicks > 0) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "tickDeath", at = @At("HEAD"), cancellable = true)
    private void temporaldisjunction$cancelDeathTickDuringRewindRevive(CallbackInfo ci) {
        if (rewindReviveTicks > 0) {
            ((ILivingEntity) (Object) this).setDeathTime(0);
            ((ILivingEntity) (Object) this).setDead(false);
            ci.cancel();
        }
    }

    @Inject(method = "die", at = @At("HEAD"), cancellable = true)
    private void temporaldisjunction$cancelDieDuringRewindRevive(DamageSource damageSource, CallbackInfo ci) {
        if (rewindReviveTicks > 0) {
            ((ILivingEntity) (Object) this).setDeathTime(0);
            ((ILivingEntity) (Object) this).temporaldisjunction$setHurtTime(0);
            ((ILivingEntity) (Object) this).setDead(false);
            if (!this.level().isClientSide() && ((LivingEntity) (Object) this).getHealth() <= 0.0F) {
                ((LivingEntity) (Object) this).setHealth(1.0F);
            }
            ci.cancel();
        }
    }


    @Inject(at = @At(value = "HEAD"), method = "die")
    private void onDeath(DamageSource damageSource, CallbackInfo ci) {


        if (level().isClientSide()) {
            return;
        }

        Entity entity = this;
        String dimension = this.level().dimension().identifier().toString();


        DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(entity.position(), dimension);


        if (region == null || !region.isRewind) {


//               //TemporalDisjunctionMod.LOGGER.info("Entity death: " + this.getType() + "," + this.getUuid());
            long time = region == null ? this.level().getGameTime() : region.time;

            TagValueOutput output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, this.registryAccess());

            this.saveWithoutId(output);

//            if (this.getType() == EntityType.PLAYER)
//
//                ExampleMod.log("entity destroyed(living); " + this.getType() + "," + writeView.getNbt());

            MemoryBundle memory = new MemoryBundle(MemoryBundle.MemoryType.ENTITY_DESTROY, this.getUUID(), entity.level().dimension(),
                    output
                    , entity.getType(), entity.position(), entity.getYRot(), entity.getXRot());
            ;
            RewindEngine.remember(dimension, time, memory);


            TemporalDisjunctionMod.entityVelocityMap.remove(this.getUUID());

            UUID thisUUID = UUID.fromString(this.getStringUUID());

//
            TemporalDisjunctionMod.attributeContainerMap.removeByValue(thisUUID);
            TemporalDisjunctionMod.attributeInstanceMap.removeByValue(thisUUID);


        }

    }

    @Inject(at = @At(value = "TAIL"), method = "<init>")
    private void onInit(EntityType<? extends LivingEntity> entityType, Level world, CallbackInfo info) {

        AttributeSupplier defaultAttributeContainer = DefaultAttributes.getSupplier(entityType);


        AttributeMap attributes1 = new EntityReferencedAttributeContainer(defaultAttributeContainer, this);

        attributes1.assignAllValues(this.attributes);

        this.attributes = attributes1;

    }

    @Inject(at = @At(value = "HEAD"), method = "onEffectAdded")
    private void onStatusEffectApplied(MobEffectInstance effect, @Nullable Entity source, CallbackInfo info) {

        if (effect.is(ModStatusEffects.TEMPORAL_INSULATION)) {
            entityData.set(TEMPORAL_INSULATED, true);
            return;
        }


        if (!this.level().isClientSide()) {
            DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(position(), this.level().dimension().identifier().toString());

            if (region == null || !region.isRewind) {
                long time = region == null ? this.level().getGameTime() : region.time;
                MemoryBundle memory = new MemoryBundle(MemoryBundle.MemoryType.STATUS_EFFECT_UPDATE, this.level().dimension(), this.getUUID(), this.position(), "apply", effect);
                RewindEngine.remember(this.level().dimension().identifier().toString(), time, memory);
            }

        }

    }


    @Inject(at = @At(value = "HEAD"), method = "onEffectsRemoved")
    private void onStatusEffectRemoved(Collection<MobEffectInstance> effects, CallbackInfo ci) {


        if (!this.level().isClientSide()) {
            DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(position(), this.level().dimension().identifier().toString());

            if (region == null || !region.isRewind) {

                for (MobEffectInstance effect : effects) {

                    if (effect.is(ModStatusEffects.TEMPORAL_INSULATION)) {
                        entityData.set(TEMPORAL_INSULATED, false);
                        continue;
                    }

                    long time = region == null ? this.level().getGameTime() : region.time;
                    MemoryBundle memory = new MemoryBundle(MemoryBundle.MemoryType.STATUS_EFFECT_UPDATE, this.level().dimension(), this.getUUID(), this.position(), "remove", effect);
                    RewindEngine.remember(this.level().dimension().identifier().toString(), time, memory);
                }


            }

        }

    }


    @Inject(at = @At(value = "HEAD"), method = "swing(Lnet/minecraft/world/InteractionHand;Z)V")
    private void onEntitySwingHand(InteractionHand hand, boolean bl, CallbackInfo info) {


        String dimension = this.level().dimension().identifier().toString();


        DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(this.position(), dimension);


        if ((region == null || !region.isRewind) && !this.level().isClientSide()) {

            long time = region == null ? this.level().getGameTime() : region.time;
            MemoryBundle memory = new MemoryBundle(MemoryBundle.MemoryType.HAND_SWING, this.getUUID(), this.level().dimension(), this.position(), hand, bl);
            ;
            RewindEngine.remember(dimension, time, memory);


        }
    }


    @Inject(at = @At(value = "HEAD"), method = "actuallyHurt", cancellable = true)
    private void onDamaged(ServerLevel world, DamageSource source, float amount, CallbackInfo info) {

        String dimension = this.level().dimension().identifier().toString();


        DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(this.position(), dimension);


        if (region == null || !region.isRewind) {


            long time = region == null ? this.level().getGameTime() : region.time;
            MemoryBundle memory = new MemoryBundle(MemoryBundle.MemoryType.ENTITY_DAMAGED, this.getUUID(), this.level().dimension(), this.position());
            ;
            RewindEngine.remember(dimension, time, memory);


        } else if (region != null && region.isRewind)
            info.cancel();

    }

    @Inject(at = @At("HEAD"), method = "setLastHurtByMob")
    private void temporaldisjunction$rememberAggroSourceChange(LivingEntity attacker, CallbackInfo info) {
        if (this.level().isClientSide() || RewindEngine.isReplaying() || !((Object) this instanceof Mob mob)) {
            return;
        }

        LivingEntity oldLastHurtByMob = this.getLastHurtByMob();
        String dimension = this.level().dimension().identifier().toString();
        DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(this.position(), dimension);
        if (region != null && region.isRewind) {
            return;
        }

        NeutralMob neutralMob = mob instanceof NeutralMob neutral ? neutral : null;
        EntityReference<LivingEntity> oldPersistentAngerTarget = neutralMob == null ? null : neutralMob.getPersistentAngerTarget();
        long oldPersistentAngerEndTime = neutralMob == null ? 0L : neutralMob.getPersistentAngerEndTime();
        LivingEntity oldTarget = mob.getTarget();
        long time = region == null ? this.level().getGameTime() : region.time;

        MemoryBundle memory = new MemoryBundle(
                MemoryBundle.MemoryType.ENTITY_TARGET_UPDATE,
                this.level().dimension(),
                this.getUUID(),
                this.position(),
                oldTarget == null ? null : oldTarget.getUUID(),
                oldLastHurtByMob == null ? null : oldLastHurtByMob.getUUID(),
                oldPersistentAngerTarget,
                oldPersistentAngerEndTime,
                this.getLastHurtByMobTimestamp()
        );
        RewindEngine.remember(dimension, time, memory);
    }


    @Inject(at = @At(value = "HEAD"), method = "setItemSlot")
    private void onEntityEquip(EquipmentSlot slot, ItemStack stack, CallbackInfo info) {


        if (!this.level().isClientSide() && this.getType() != EntityType.PLAYER) {
            String dimension = this.level().dimension().identifier().toString();

            DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(this.position(), dimension);

            if (region == null || !region.isRewind) {

                ItemStack oldStack = this.equipment.get(slot);

                long time = region == null ? this.level().getGameTime() : region.time;
                MemoryBundle memory = new MemoryBundle(MemoryBundle.MemoryType.ENTITY_EQUIP, this.getUUID(), this.level().dimension(), this.position(), slot, oldStack == null ? ItemStack.EMPTY : oldStack);
                ;
                RewindEngine.remember(dimension, time, memory);

                ;

            }
        }


    }

}
