package com.infiniteplay.temporaldisjunction;

import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.Block;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.resources.Identifier;

import java.util.function.Function;

public class ModBlocks {

    public static final Block TEMPORAL_ORE = register("temporal_ore", Block::new, BlockBehaviour.Properties.of().strength(5.0f).sound(SoundType.AMETHYST), true, Rarity.UNCOMMON);
    public static final Block TEMPORAL_BLOCK = register("temporal_block", Block::new, BlockBehaviour.Properties.of().strength(5.0f).sound(SoundType.AMETHYST), true, Rarity.RARE);
    public static final Block TEMPORAL_DISJUNCTION_UNIT_BLOCK = register("temporal_disjunction_unit", TemporalDisjunctionUnitBlock::new, BlockBehaviour.Properties.of().strength(5.0f).sound(SoundType.AMETHYST), true, Rarity.EPIC);


    public static void initialize() {

        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.INGREDIENTS).register((creativeTab) -> {
            creativeTab.accept(TEMPORAL_ORE.asItem());
            creativeTab.accept(TEMPORAL_BLOCK.asItem());
        });

        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.REDSTONE_BLOCKS).register((creativeTab) -> {
            creativeTab.accept(TEMPORAL_DISJUNCTION_UNIT_BLOCK.asItem());
        });


    }

    private static Block register(String name, Function<BlockBehaviour.Properties, Block> blockFactory, BlockBehaviour.Properties settings, boolean shouldRegisterItem, Rarity rarity) {
        // Create a registry key for the block
        ResourceKey<Block> blockKey = keyOfBlock(name);
        // Create the block instance
        Block block = blockFactory.apply(settings.setId(blockKey));

        if (shouldRegisterItem) {

            ResourceKey<Item> itemKey = keyOfItem(name);

            BlockItem blockItem = new BlockItem(block, new Item.Properties().setId(itemKey).rarity(rarity));
            Registry.register(BuiltInRegistries.ITEM, itemKey, blockItem);
        }

        return Registry.register(BuiltInRegistries.BLOCK, blockKey, block);
    }

    private static ResourceKey<Block> keyOfBlock(String name) {
        return ResourceKey.create(Registries.BLOCK, Identifier.fromNamespaceAndPath("temporaldisjunction", name));
    }

    private static ResourceKey<Item> keyOfItem(String name) {
        return ResourceKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath("temporaldisjunction", name));
    }

    private static ResourceKey<CreativeModeTab> vanillaTab(String name) {
        return ResourceKey.create(Registries.CREATIVE_MODE_TAB, Identifier.withDefaultNamespace(name));
    }
}
