package com.infiniteplay.temporaldisjunction.mixin.client;

import com.infiniteplay.temporaldisjunction.DisjunctionField;
import com.infiniteplay.temporaldisjunction.TemporalDisjunctionUnit;
import com.infiniteplay.temporaldisjunction.TemporalDisjunctionUnitClient;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.Leashable;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(MobEntity.class)
public abstract class MobEntityMixinClient extends LivingEntity implements Leashable {
    @Shadow
    public abstract void setAiDisabled(boolean aiDisabled);

    @Shadow
    @Nullable
    private Leashable.LeashData leashData;

    protected MobEntityMixinClient(EntityType<? extends LivingEntity> entityType, World world) {
        super(entityType, world);
    }

    @Inject(at = @At(value = "HEAD"), method = "isAiDisabled", cancellable = true)
    private void onIsAIDisabled(CallbackInfoReturnable<Boolean> info) {
        DisjunctionField region = TemporalDisjunctionUnitClient.getDisjunctionFieldOfClient(this.getEntityPos());
        if (region != null && region.isRewind && !TemporalDisjunctionUnit.isEntityImmune(this)) {
            info.setReturnValue(true);
        }
    }
}
