package com.infiniteplay.temporaldisjunction.mixin;


import com.infiniteplay.temporaldisjunction.DisjunctionField;
import com.infiniteplay.temporaldisjunction.RewindEngine;
import com.infiniteplay.temporaldisjunction.MemoryBundle;
import com.infiniteplay.temporaldisjunction.TemporalDisjunctionUnit;
import net.minecraft.entity.player.HungerManager;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.math.MathHelper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(HungerManager.class)
public class HungerManagerMixin {

    private int prevFoodLevel = -1;
    private float prevSaturation = -1;

    @Shadow
    private int foodLevel;

    @Shadow
    private float saturationLevel;
    private PlayerEntity playerInstance;


    @Inject(at = @At(value = "HEAD"), method = "add")
    private void onAdd(int food, float saturationModifier, CallbackInfo info) {


        if (playerInstance != null && !playerInstance.getEntityWorld().isClient()) {


//            playerInstance.sendMessage(new LiteralTextContent("Hunger update event fired! prev food level: " + this.foodLevel),false);

            String dimension = playerInstance.getEntityWorld().getRegistryKey().getValue().toString();


            DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(playerInstance.getEntityPos(), dimension);


            if (region == null || !region.isRewind) {

                long time = region == null ? playerInstance.getEntityWorld().getTime() : region.time;

                MemoryBundle memory = new MemoryBundle(MemoryBundle.MemoryType.HUNGER_UPDATE, playerInstance.getUuid(), playerInstance.getEntityPos(), playerInstance.getEntityWorld().getRegistryKey(), this.foodLevel, this.saturationLevel);

                RewindEngine.remember(dimension, time, memory);
            }
        }

    }

    @Inject(at = @At(value = "TAIL"), method = "update")
    private void onUpdate(ServerPlayerEntity player, CallbackInfo ci) {

        if (playerInstance == null) playerInstance = player;

        if (prevFoodLevel == -1) {
            prevFoodLevel = foodLevel;
        }

        if (MathHelper.approximatelyEquals(prevSaturation, -1)) {
            prevSaturation = saturationLevel;
        }


        if (!player.getEntityWorld().isClient()) {
            if (this.prevFoodLevel != this.foodLevel
                    || !MathHelper.approximatelyEquals(prevSaturation, saturationLevel)
            ) {
                String dimension = player.getEntityWorld().getRegistryKey().getValue().toString();

                DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(player.getEntityPos(), dimension);


                if (region == null || !region.isRewind) {
                    long time = region == null ? player.getEntityWorld().getTime() : region.time;

                    MemoryBundle memory = new MemoryBundle(MemoryBundle.MemoryType.HUNGER_UPDATE, player.getUuid(), player.getEntityPos(), player.getEntityWorld().getRegistryKey(), this.prevFoodLevel, this.prevSaturation);

                    RewindEngine.remember(dimension, time, memory);
                }
            }

            prevFoodLevel = foodLevel;
            prevSaturation = saturationLevel;
        }

    }
}
