package com.infiniteplay.temporaldisjunction.mixin;


import com.infiniteplay.temporaldisjunction.MemoryBundle;
import com.infiniteplay.temporaldisjunction.DisjunctionField;
import com.infiniteplay.temporaldisjunction.RewindEngine;
import com.infiniteplay.temporaldisjunction.TemporalDisjunctionUnit;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(FoodData.class)
public class HungerManagerMixin {

    private int prevFoodLevel = -1;
    private float prevSaturation = -1;

    @Shadow
    private int foodLevel;

    @Shadow
    private float saturationLevel;
    private Player playerInstance;


    @Inject(at = @At(value = "HEAD"), method = "add")
    private void onAdd(int food, float saturationModifier, CallbackInfo info) {


        if (playerInstance != null && !playerInstance.level().isClientSide()) {


//            playerInstance.sendMessage(new LiteralTextContent("Hunger update event fired! prev food level: " + this.foodLevel),false);

            String dimension = playerInstance.level().dimension().identifier().toString();


            DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(playerInstance.position(), dimension);


            if (region == null || !region.isRewind) {

                long time = region == null ? playerInstance.level().getGameTime() : region.time;

                MemoryBundle memory = new MemoryBundle(MemoryBundle.MemoryType.HUNGER_UPDATE, playerInstance.getUUID(), playerInstance.position(), playerInstance.level().dimension(), this.foodLevel, this.saturationLevel);

                RewindEngine.remember(dimension, time, memory);
            }
        }

    }

    @Inject(at = @At(value = "TAIL"), method = "tick")
    private void onUpdate(ServerPlayer player, CallbackInfo ci) {

        if (playerInstance == null) playerInstance = player;

        if (prevFoodLevel == -1) {
            prevFoodLevel = foodLevel;
        }

        if (Mth.equal(prevSaturation, -1)) {
            prevSaturation = saturationLevel;
        }


        if (!player.level().isClientSide()) {
            if (this.prevFoodLevel != this.foodLevel
                    || !Mth.equal(prevSaturation, saturationLevel)
            ) {
                String dimension = player.level().dimension().identifier().toString();

                DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(player.position(), dimension);


                if (region == null || !region.isRewind) {
                    long time = region == null ? player.level().getGameTime() : region.time;

                    MemoryBundle memory = new MemoryBundle(MemoryBundle.MemoryType.HUNGER_UPDATE, player.getUUID(), player.position(), player.level().dimension(), this.prevFoodLevel, this.prevSaturation);

                    RewindEngine.remember(dimension, time, memory);
                }
            }

            prevFoodLevel = foodLevel;
            prevSaturation = saturationLevel;
        }

    }
}
