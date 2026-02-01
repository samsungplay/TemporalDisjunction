package com.infiniteplay.temporaldisjunction.mixin;

import net.minecraft.village.VillagerGossips;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.Map;

@Mixin(VillagerGossips.class)
public interface IVillagerGossips {
    @Accessor
    Map getEntityReputation();
}
