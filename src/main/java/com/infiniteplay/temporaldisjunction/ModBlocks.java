package com.infiniteplay.temporaldisjunction;

import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.Block;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroups;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.sound.BlockSoundGroup;
import net.minecraft.util.Identifier;
import net.minecraft.util.Rarity;

import java.util.function.Function;

public class ModBlocks {

    public static final Block TEMPORAL_ORE = register("temporal_ore", Block::new, AbstractBlock.Settings.create().strength(5.0f).sounds(BlockSoundGroup.AMETHYST_BLOCK), true, Rarity.UNCOMMON);
    public static final Block TEMPORAL_BLOCK = register("temporal_block", Block::new, AbstractBlock.Settings.create().strength(5.0f).sounds(BlockSoundGroup.AMETHYST_BLOCK), true, Rarity.RARE);
    public static final Block TEMPORAL_DISJUNCTION_UNIT_BLOCK = register("temporal_disjunction_unit", TemporalDisjunctionUnitBlock::new, AbstractBlock.Settings.create().strength(5.0f).sounds(BlockSoundGroup.AMETHYST_BLOCK), true, Rarity.EPIC);


    public static void initialize() {
        ItemGroupEvents.modifyEntriesEvent(ItemGroups.INGREDIENTS)
                .register((itemGroup) -> {
                    itemGroup.add(TEMPORAL_ORE.asItem());
                    itemGroup.add(TEMPORAL_BLOCK.asItem());
                });
        ItemGroupEvents.modifyEntriesEvent(ItemGroups.REDSTONE)
                .register((itemGroup) -> {
                    itemGroup.add(TEMPORAL_DISJUNCTION_UNIT_BLOCK.asItem());
                });

    }

    private static Block register(String name, Function<AbstractBlock.Settings, Block> blockFactory, AbstractBlock.Settings settings, boolean shouldRegisterItem, Rarity rarity) {
        // Create a registry key for the block
        RegistryKey<Block> blockKey = keyOfBlock(name);
        // Create the block instance
        Block block = blockFactory.apply(settings.registryKey(blockKey));

        if (shouldRegisterItem) {

            RegistryKey<Item> itemKey = keyOfItem(name);

            BlockItem blockItem = new BlockItem(block, new Item.Settings().registryKey(itemKey).rarity(rarity));
            Registry.register(Registries.ITEM, itemKey, blockItem);
        }

        return Registry.register(Registries.BLOCK, blockKey, block);
    }

    private static RegistryKey<Block> keyOfBlock(String name) {
        return RegistryKey.of(RegistryKeys.BLOCK, Identifier.of("temporaldisjunction", name));
    }

    private static RegistryKey<Item> keyOfItem(String name) {
        return RegistryKey.of(RegistryKeys.ITEM, Identifier.of("temporaldisjunction", name));
    }
}
