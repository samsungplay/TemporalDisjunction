package com.infiniteplay.temporaldisjunction.mixin;

import com.infiniteplay.temporaldisjunction.*;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.mojang.logging.LogUtils;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.*;
import net.minecraft.entity.ai.brain.Brain;
import net.minecraft.entity.attribute.*;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.item.ItemStack;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.storage.NbtWriteView;
import net.minecraft.util.ErrorReporter;
import net.minecraft.util.Hand;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.*;

@Mixin(LivingEntity.class)
public abstract class LivingEntityMixin extends Entity implements LivingEntityAccessor {
    @Shadow
    public abstract Brain<?> getBrain();

    @Mutable
    @Shadow
    @Final
    private AttributeContainer attributes;

    @Shadow
    @Final
    protected EntityEquipment equipment;

    @Shadow
    @Final
    private Map<RegistryEntry<StatusEffect>, StatusEffectInstance> activeStatusEffects;

    @Shadow
    protected abstract void onStatusEffectUpgraded(StatusEffectInstance effect, boolean reapplyEffect, @Nullable Entity source);

    @Shadow
    protected abstract void onStatusEffectsRemoved(Collection<StatusEffectInstance> effects);

    @Shadow
    private boolean effectsChanged;

    @Shadow
    protected abstract void updatePotionVisibility();

    @Shadow
    protected abstract void updateGlowing();

    @Shadow
    @Final
    private static TrackedData<List<ParticleEffect>> POTION_SWIRLS;

    @Shadow
    @Final
    private static TrackedData<Boolean> POTION_SWIRLS_AMBIENT;

    @Shadow
    public abstract boolean addStatusEffect(StatusEffectInstance effect);

    @Shadow
    public abstract boolean hasStatusEffect(RegistryEntry<StatusEffect> effect);

    public LivingEntityMixin(EntityType<?> type, World world) {
        super(type, world);
    }

    @Unique
    private int rewindDeathTime;

    @Override
    public int getRewindDeathTime() {
        return rewindDeathTime;
    }

    @Override
    public void setRewindDeathTime(int rewindDeathTime) {
        this.rewindDeathTime = rewindDeathTime;
    }


    @ModifyExpressionValue(
            method = "tickStatusEffects",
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
            method = "tickStatusEffects",
            at = @At(
                    value = "INVOKE",
                    target = "Ljava/util/Iterator;next()Ljava/lang/Object;", ordinal = 1)
    )
    private Object modifyIteratorNext(Object original) {
        ((StatusEffectInstanceAccessor) original).setEntityInstance((LivingEntity) (Object) this);
        return original;
    }

    @Inject(method = "tickStatusEffects", at = @At("TAIL"))
    private void onTickStatusEffectsEnd(CallbackInfo ci) {
        if (dataTracker.get(TEMPORAL_INSULATED) && !this.hasStatusEffect(ModStatusEffects.TEMPORAL_INSULATION)) {
            dataTracker.set(TEMPORAL_INSULATED, false);
        }
    }

    @Inject(at = @At(value = "HEAD"), method = "handleStatus")
    private void onHandleStatus(byte status, CallbackInfo ci) {
        if (status == (byte) 127) {
            this.setRewindDeathTime(1);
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
    public TrackedData<Boolean> getTemporalInsulationTrackedDataKey() {
        return TEMPORAL_INSULATED;
    }

    @Unique


    @Override
    public boolean hasTemporalInsulation() {
        return dataTracker.get(TEMPORAL_INSULATED);
    }

    @Unique
    private static final TrackedData<Boolean> TEMPORAL_INSULATED =
            DataTracker.registerData(LivingEntity.class, TrackedDataHandlerRegistry.BOOLEAN);

    @Inject(method = "initDataTracker", at = @At("HEAD"))
    private void onInit(DataTracker.Builder builder, CallbackInfo ci) {
        builder.add(TEMPORAL_INSULATED, false);
    }


    @Inject(at = @At(value = "HEAD"), method = "tick")
    private void onTick(CallbackInfo ci) {


        if (!this.getEntityWorld().isClient()) {
            if (isTemporalInsulatorSuitEquipped()) {
                this.addStatusEffect(new StatusEffectInstance(ModStatusEffects.TEMPORAL_INSULATION, 20 * 3, 0, true, false));
            }
        }


        if (rewindDeathTime > 0) {
            rewindDeathTime++;
            if (rewindDeathTime == 20) {
                rewindDeathTime = 0;
            }
        }
    }


    @Inject(at = @At(value = "HEAD"), method = "onDeath")
    private void onDeath(DamageSource damageSource, CallbackInfo ci) {


        if (getEntityWorld().isClient()) {
            return;
        }

        Entity entity = this;
        String dimension = this.getEntityWorld().getRegistryKey().getValue().toString();


        DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(entity.getEntityPos(), dimension);


        if (region == null || !region.isRewind) {


//               //TemporalDisjunctionMod.LOGGER.info("Entity death: " + this.getType() + "," + this.getUuid());
            long time = region == null ? this.getEntityWorld().getTime() : region.time;

            NbtWriteView writeView = NbtWriteView.create(new ErrorReporter.Logging(this.getErrorReporterContext(), LogUtils.getLogger()), this.getRegistryManager());

            entity.writeData(writeView);

//            if (this.getType() == EntityType.PLAYER)
//
//                ExampleMod.log("entity destroyed(living); " + this.getType() + "," + writeView.getNbt());

            MemoryBundle memory = new MemoryBundle(MemoryBundle.MemoryType.ENTITY_DESTROY, this.getUuid(), entity.getEntityWorld().getRegistryKey(),
                    writeView
                    , entity.getType(), entity.getEntityPos(), entity.getYaw(), entity.getPitch());
            ;
            RewindEngine.remember(dimension, time, memory);


            TemporalDisjunctionMod.entityVelocityMap.remove(this.getUuid());

            UUID thisUUID = UUID.fromString(this.getUuidAsString());

//
            TemporalDisjunctionMod.attributeContainerMap.removeByValue(thisUUID);
            TemporalDisjunctionMod.attributeInstanceMap.removeByValue(thisUUID);


        }

    }

    @Inject(at = @At(value = "TAIL"), method = "<init>")
    private void onInit(EntityType<? extends LivingEntity> entityType, World world, CallbackInfo info) {

        DefaultAttributeContainer defaultAttributeContainer = DefaultAttributeRegistry.get(entityType);


        AttributeContainer attributes1 = new EntityReferencedAttributeContainer(defaultAttributeContainer, this);

        attributes1.setFrom(this.attributes);

        this.attributes = attributes1;

    }

    @Inject(at = @At(value = "HEAD"), method = "onStatusEffectApplied")
    private void onStatusEffectApplied(StatusEffectInstance effect, @Nullable Entity source, CallbackInfo info) {

        if (effect.getEffectType() == ModStatusEffects.TEMPORAL_INSULATION) {
            dataTracker.set(TEMPORAL_INSULATED, true);
            return;
        }


        if (!this.getEntityWorld().isClient()) {
            DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(getEntityPos(), this.getEntityWorld().getRegistryKey().getValue().toString());

            if (region == null || !region.isRewind) {
                long time = region == null ? this.getEntityWorld().getTime() : region.time;
                MemoryBundle memory = new MemoryBundle(MemoryBundle.MemoryType.STATUS_EFFECT_UPDATE, this.getEntityWorld().getRegistryKey(), this.getUuid(), this.getEntityPos(), "apply", effect);
                RewindEngine.remember(this.getEntityWorld().getRegistryKey().getValue().toString(), time, memory);
            }

        }

    }


    @Inject(at = @At(value = "HEAD"), method = "onStatusEffectsRemoved")
    private void onStatusEffectRemoved(Collection<StatusEffectInstance> effects, CallbackInfo ci) {



        if (!this.getEntityWorld().isClient()) {
            DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(getEntityPos(), this.getEntityWorld().getRegistryKey().getValue().toString());

            if (region == null || !region.isRewind) {

                for (StatusEffectInstance effect : effects) {

                    if (effect.getEffectType() == ModStatusEffects.TEMPORAL_INSULATION) {
                        dataTracker.set(TEMPORAL_INSULATED, false);
                        continue;
                    }

                    long time = region == null ? this.getEntityWorld().getTime() : region.time;
                    MemoryBundle memory = new MemoryBundle(MemoryBundle.MemoryType.STATUS_EFFECT_UPDATE, this.getEntityWorld().getRegistryKey(), this.getUuid(), this.getEntityPos(), "remove", effect);
                    RewindEngine.remember(this.getEntityWorld().getRegistryKey().getValue().toString(), time, memory);
                }


            }

        }

    }


    @Inject(at = @At(value = "HEAD"), method = "swingHand(Lnet/minecraft/util/Hand;Z)V")
    private void onEntitySwingHand(Hand hand, boolean bl, CallbackInfo info) {


        String dimension = this.getEntityWorld().getRegistryKey().getValue().toString();


        DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(this.getEntityPos(), dimension);


        if ((region == null || !region.isRewind) && !this.getEntityWorld().isClient()) {

            long time = region == null ? this.getEntityWorld().getTime() : region.time;
            MemoryBundle memory = new MemoryBundle(MemoryBundle.MemoryType.HAND_SWING, this.getUuid(), this.getEntityWorld().getRegistryKey(), this.getEntityPos(), hand, bl);
            ;
            RewindEngine.remember(dimension, time, memory);


        }
    }


    @Inject(at = @At(value = "HEAD"), method = "applyDamage", cancellable = true)
    private void onDamaged(ServerWorld world, DamageSource source, float amount, CallbackInfo info) {

        String dimension = this.getEntityWorld().getRegistryKey().getValue().toString();


        DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(this.getEntityPos(), dimension);


        if (region == null || !region.isRewind) {


            long time = region == null ? this.getEntityWorld().getTime() : region.time;
            MemoryBundle memory = new MemoryBundle(MemoryBundle.MemoryType.ENTITY_DAMAGED, this.getUuid(), this.getEntityWorld().getRegistryKey(), this.getEntityPos());
            ;
            RewindEngine.remember(dimension, time, memory);


        } else if (region != null && region.isRewind)
            info.cancel();

    }


    @Inject(at = @At(value = "HEAD"), method = "equipStack")
    private void onEntityEquip(EquipmentSlot slot, ItemStack stack, CallbackInfo info) {


        if (!this.getEntityWorld().isClient() && this.getType() != EntityType.PLAYER) {
            String dimension = this.getEntityWorld().getRegistryKey().getValue().toString();

            DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(this.getEntityPos(), dimension);

            if (region == null || !region.isRewind) {

                ItemStack oldStack = this.equipment.get(slot);

                long time = region == null ? this.getEntityWorld().getTime() : region.time;
                MemoryBundle memory = new MemoryBundle(MemoryBundle.MemoryType.ENTITY_EQUIP, this.getUuid(), this.getEntityWorld().getRegistryKey(), this.getEntityPos(), slot, oldStack == null ? ItemStack.EMPTY : oldStack);
                ;
                RewindEngine.remember(dimension, time, memory);

                ;

            }
        }


    }

}
