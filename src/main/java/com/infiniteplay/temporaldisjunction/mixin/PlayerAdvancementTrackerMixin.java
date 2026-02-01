package com.infiniteplay.temporaldisjunction.mixin;

import com.infiniteplay.temporaldisjunction.*;
import net.minecraft.advancement.AdvancementEntry;
import net.minecraft.advancement.PlayerAdvancementTracker;
import net.minecraft.server.network.ServerPlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(PlayerAdvancementTracker.class)
public class PlayerAdvancementTrackerMixin {


    @Shadow
    private ServerPlayerEntity owner;

    @Inject(at = @At(value = "HEAD"), method = "grantCriterion")
    private void onGrantCriterion(AdvancementEntry advancement, String criterionName, CallbackInfoReturnable<Boolean> info) {

        DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(owner.getEntityPos(), owner.getEntityWorld().getRegistryKey().getValue().toString());

        if (region == null || !region.isRewind) {

            long time = region == null ? owner.getEntityWorld().getTime() : region.time;

            MemoryBundle memory = new MemoryBundle(MemoryBundle.MemoryType.ADVANCEMENT_UPDATE, owner.getEntityWorld().getRegistryKey(), owner.getEntityPos(), owner.getUuid(), "grant", advancement, criterionName);

            RewindEngine.remember(owner.getEntityWorld().getRegistryKey().getValue().toString(), time, memory);
        }

    }

    @Inject(at = @At(value = "HEAD"), method = "revokeCriterion")
    private void onRevokeCriterion(AdvancementEntry advancement, String criterionName, CallbackInfoReturnable<Boolean> cir) {

        DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(owner.getEntityPos(), owner.getEntityWorld().getRegistryKey().getValue().toString());


        if (region == null || !region.isRewind) {

            long time = region == null ? owner.getEntityWorld().getTime() : region.time;

            MemoryBundle memory = new MemoryBundle(MemoryBundle.MemoryType.ADVANCEMENT_UPDATE, owner.getEntityWorld().getRegistryKey(), owner.getEntityPos(), owner.getUuid(), "revoke", advancement, criterionName);

            RewindEngine.remember(owner.getEntityWorld().getRegistryKey().getValue().toString(), time, memory);
        }
    }
}
