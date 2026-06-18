package com.infiniteplay.temporaldisjunction.mixin;

import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;


@Mixin(Villager.class)
public interface IVillagerEntity {

    @Invoker("setTradingPlayer")
    void invokeBeginTradeWith(Player player);

    @Invoker("resetSpecialPrices")
    void invokeResetSpecialPrices();

    @Invoker("updateSpecialPrices")
    void invokeUpdateSpecialPrices(Player player);

    @Accessor("lastGossipTime")
    long getGossipStartTime();

    @Accessor("lastGossipTime")
    void setGossipStartTime(long time);

    @Accessor("lastGossipDecayTime")
    void setLastGossipDecayTime(long time);

    @Accessor("updateMerchantTimer")
    void setLevelUpTimer(int time);

    @Accessor("increaseProfessionLevelOnUpdate")
    void setLevelingUp(boolean levelingUp);

    @Accessor("lastRestockGameTime")
    void setLastRestockTime(long time);

    @Accessor("numberOfRestocksToday")
    void setRestocksToday(int count);

    @Accessor("lastRestockCheckDay")
    void setLastRestockCheckTime(long time);

}
