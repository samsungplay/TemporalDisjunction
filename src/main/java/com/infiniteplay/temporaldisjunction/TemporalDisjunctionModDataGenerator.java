package com.infiniteplay.temporaldisjunction;

import net.fabricmc.fabric.api.datagen.v1.DataGeneratorEntrypoint;
import net.fabricmc.fabric.api.datagen.v1.FabricDataGenerator;

public class TemporalDisjunctionModDataGenerator implements DataGeneratorEntrypoint {

    @Override
    public void onInitializeDataGenerator(FabricDataGenerator generator) {
        FabricDataGenerator.Pack pack = generator.createPack();
        pack.addProvider(EnchantmentGenerator::new);
        pack.addProvider(TemporalDisjunctionRecipeProvider::new);
        pack.addProvider(TemporalDisjunctionBlockLootProvider::new);
    }

}