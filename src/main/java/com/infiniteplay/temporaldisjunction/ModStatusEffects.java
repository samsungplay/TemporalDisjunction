package com.infiniteplay.temporaldisjunction;

import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.util.Identifier;

public class ModStatusEffects {
    public static RegistryEntry<StatusEffect> TEMPORAL_INSULATION;

    public static void initialize()  {
       TEMPORAL_INSULATION = Registry.registerReference(Registries.STATUS_EFFECT, Identifier.of("temporaldisjunction", "temporal_insulation"), new TemporalInsulationStatusEffect());
    }

}
