package com.infiniteplay.temporaldisjunction;

import net.fabricmc.fabric.api.datagen.v1.FabricPackOutput;
import net.fabricmc.fabric.api.datagen.v1.provider.FabricBlockLootSubProvider;
import net.minecraft.core.HolderLookup;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.providers.number.UniformGenerator;

import java.util.concurrent.CompletableFuture;

public class TemporalDisjunctionBlockLootProvider extends FabricBlockLootSubProvider {


    protected TemporalDisjunctionBlockLootProvider(FabricPackOutput packOutput, CompletableFuture<HolderLookup.Provider> registriesFuture) {
        super(packOutput, registriesFuture);
    }

    @Override
    public void generate() {
        dropSelf(ModBlocks.TEMPORAL_BLOCK);
        add(ModBlocks.TEMPORAL_ORE, LootTable.lootTable().withPool(applyExplosionCondition(ModItems.TEMPORAL_FRAGMENT, LootPool.lootPool()
                .setRolls(UniformGenerator.between(1, 3))
                .add(LootItem.lootTableItem(ModItems.TEMPORAL_FRAGMENT))))
        );
    }
}
