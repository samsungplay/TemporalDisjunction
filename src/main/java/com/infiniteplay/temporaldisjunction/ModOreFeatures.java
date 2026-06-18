package com.infiniteplay.temporaldisjunction;

import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.fabricmc.fabric.api.biome.v1.BiomeSelectors;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;

public class ModOreFeatures {

    public static ResourceKey<PlacedFeature> TEMPORAL_ORE_PLACED_KEY;

    public static void initialize() {
        TEMPORAL_ORE_PLACED_KEY = ResourceKey.create(Registries.PLACED_FEATURE, Identifier.fromNamespaceAndPath("temporaldisjunction", "temporal_ore"));
        BiomeModifications.addFeature(
                BiomeSelectors.foundInTheEnd(),
                GenerationStep.Decoration.UNDERGROUND_ORES,
                TEMPORAL_ORE_PLACED_KEY
        );
    }

}
