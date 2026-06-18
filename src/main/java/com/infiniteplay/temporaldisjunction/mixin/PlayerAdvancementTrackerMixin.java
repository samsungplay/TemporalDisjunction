package com.infiniteplay.temporaldisjunction.mixin;

import com.infiniteplay.temporaldisjunction.*;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.server.PlayerAdvancements;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(PlayerAdvancements.class)
public class PlayerAdvancementTrackerMixin {


    @Shadow
    private ServerPlayer player;

    @Inject(at = @At("HEAD"), method = "award")
    private void onGrantCriterion(AdvancementHolder advancement, String criterionName, CallbackInfoReturnable<Boolean> info) {

        DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(
                player.position(),
                player.level().dimension().identifier().toString()
        );

        if (region == null || !region.isRewind) {

            long time = region == null ? player.level().getGameTime() : region.time;

            MemoryBundle memory = new MemoryBundle(
                    MemoryBundle.MemoryType.ADVANCEMENT_UPDATE,
                    player.level().dimension(),
                    player.position(),
                    player.getUUID(),
                    "grant",
                    advancement,
                    criterionName
            );

            RewindEngine.remember(player.level().dimension().identifier().toString(), time, memory);
        }

    }

    @Inject(at = @At("HEAD"), method = "revoke")
    private void onRevokeCriterion(AdvancementHolder advancement, String criterionName, CallbackInfoReturnable<Boolean> cir) {

        DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(
                player.position(),
                player.level().dimension().identifier().toString()
        );


        if (region == null || !region.isRewind) {

            long time = region == null ? player.level().getGameTime() : region.time;

            MemoryBundle memory = new MemoryBundle(
                    MemoryBundle.MemoryType.ADVANCEMENT_UPDATE,
                    player.level().dimension(),
                    player.position(),
                    player.getUUID(),
                    "revoke",
                    advancement,
                    criterionName
            );

            RewindEngine.remember(player.level().dimension().identifier().toString(), time, memory);
        }
    }
}
