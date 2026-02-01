package com.infiniteplay.temporaldisjunction.mixin;

import com.infiniteplay.temporaldisjunction.*;
import net.minecraft.entity.*;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.world.World;
import net.minecraft.world.attribute.WorldEnvironmentAttributeAccess;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.UUID;

@Mixin(MobEntity.class)
public abstract class MobEntityMixin extends LivingEntity implements Leashable {

    @Shadow
    public abstract void setAiDisabled(boolean aiDisabled);

    @Shadow
    @Nullable
    private Leashable.LeashData leashData;
    private DisjunctionField lastEnteredRegion;

    protected MobEntityMixin(EntityType<? extends LivingEntity> entityType, World world) {
        super(entityType, world);
    }

    @Inject(at = @At(value = "HEAD"), method = "isAiDisabled", cancellable = true)
    private void onIsAIDisabled(CallbackInfoReturnable<Boolean> info) {
        if(!this.getEntityWorld().isClient()) {
            DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(this.getEntityPos(), this.getEntityWorld().getRegistryKey().getValue().toString());
            if (region != null && region.isRewind && !TemporalDisjunctionUnit.isEntityImmune(this)) {
                info.setReturnValue(true);
            }
        }
    }

    private void snapshotLeashData(Entity previousLeashHolder) {
        DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(this.getEntityPos(), this.getEntityWorld().getRegistryKey().getValue().toString());
        if (region == null || !region.isRewind) {

            long time = region == null ? this.getEntityWorld().getTime() : region.time;
            UUID previousLeashHolderUUID = previousLeashHolder != null ? previousLeashHolder.getUuid() : null;
            MemoryBundle memory = new MemoryBundle(MemoryBundle.MemoryType.LEASH_UPDATE, this.getEntityWorld().getRegistryKey(), this.getUuid(), previousLeashHolderUUID);
            String dimension = this.getEntityWorld().getRegistryKey().getValue().toString();
            RewindEngine.remember(dimension, time, memory);
        }
    }

    @Override
    public void attachLeash(Entity leashHolder, boolean sendPacket) {
        if (!this.getEntityWorld().isClient()) {
//            ExampleMod.log("previous leash holder:" + (getLeashHolder() != null ? getLeashHolder().getType() : null));
//            ExampleMod.log( leashHolder.getType() + " leashed " + this.getType());
            snapshotLeashData(this.getLeashHolder());
        }

        Leashable.super.attachLeash(leashHolder, sendPacket);
    }

    @Override
    public void detachLeashWithoutDrop() {
        Entity previousLeashHolder = this.getLeashHolder();

        if (!this.getEntityWorld().isClient() && previousLeashHolder != null) {
//            ExampleMod.log( getLeashHolder().getType() + " unleashed " + this.getType());
            snapshotLeashData(previousLeashHolder);
        }
        Leashable.super.detachLeashWithoutDrop();
    }

    @Override
    public void detachLeash() {
        Entity previousLeashHolder = this.getLeashHolder();
        if (!this.getEntityWorld().isClient() && previousLeashHolder != null) {
//            ExampleMod.log( getLeashHolder().getType() + " unleashed " + this.getType());
            snapshotLeashData(previousLeashHolder);
        }
        Leashable.super.detachLeash();
    }

    @Redirect(
            method = "isAffectedByDaylight",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/World;getEnvironmentAttributes()Lnet/minecraft/world/attribute/WorldEnvironmentAttributeAccess;"
            )
    )
    private WorldEnvironmentAttributeAccess modifyEnvironmentAttributes(World world) {
        if (world.isClient()) {
            return world.getEnvironmentAttributes();
        }

        DisjunctionField field = TemporalDisjunctionUnit.getDisjunctionFieldOf(
                this.getEntityPos(),
                world.getRegistryKey().getValue().toString()
        );
        if (field == null) {
            return world.getEnvironmentAttributes();
        }

        long regionTime = world.getDimension().hasFixedTime()
                ? world.getTimeOfDay()
                : field.timeOfDay % 24000L;
        if (world instanceof ServerWorld serverWorld) {
            return FieldLightingProvider.buildEnvironmentAccess(serverWorld, regionTime, field);
        }
        return world.getEnvironmentAttributes();
    }
}
