package com.infiniteplay.temporaldisjunction.mixin.client;

import com.infiniteplay.temporaldisjunction.DisjunctionField;
import com.infiniteplay.temporaldisjunction.TemporalDisjunctionUnit;
import com.infiniteplay.temporaldisjunction.TemporalDisjunctionUnitClient;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Leashable;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Mob.class)
public abstract class MobEntityMixinClient extends LivingEntity implements Leashable {
    @Shadow
    public abstract void setNoAi(boolean noAi);

    @Shadow
    @Nullable
    private Leashable.LeashData leashData;

    protected MobEntityMixinClient(EntityType<? extends LivingEntity> entityType, Level world) {
        super(entityType, world);
    }

    @Inject(at = @At(value = "HEAD"), method = "isNoAi", cancellable = true)
    private void onIsAIDisabled(CallbackInfoReturnable<Boolean> info) {
        DisjunctionField region = TemporalDisjunctionUnitClient.getDisjunctionFieldOfClient(this.position());
        if (region != null && region.isRewind && !TemporalDisjunctionUnit.isEntityImmune(this)) {
            info.setReturnValue(true);
        }
    }
}
