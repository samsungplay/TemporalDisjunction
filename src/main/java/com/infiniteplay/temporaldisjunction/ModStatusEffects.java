package com.infiniteplay.temporaldisjunction;

import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.effect.MobEffect;

public class ModStatusEffects {
    public static Holder.Reference<MobEffect> TEMPORAL_INSULATION;

    public static void initialize()  {
       TEMPORAL_INSULATION = Registry.registerForHolder(BuiltInRegistries.MOB_EFFECT, Identifier.fromNamespaceAndPath("temporaldisjunction", "temporal_insulation"), new TemporalInsulationStatusEffect());
    }

}
